package dev.axyl.launcher.apps

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.axyl.launcher.Tuning
import dev.axyl.launcher.data.IconShape
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Lists launchable apps through LauncherApps for every accessible profile (owner first, then
 * secondary/work profiles when available) on a background dispatcher, computes the A-Z index
 * before publishing, and renders icons into an in-memory cache off the main thread. Icons come
 * from the optional selected icon pack with per-app fallback to the system, and are masked and
 * optionally tinted using the persisted appearance settings.
 */
class AppRepository(context: Context) {
    private val appContext = context.applicationContext
    private val launcherApps: LauncherApps? = appContext.getSystemService(LauncherApps::class.java)
    private val packageManager = appContext.packageManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val generation = AtomicLong(0)
    private val iconGeneration = AtomicLong(0)

    private val _index = MutableStateFlow(AppIndex.Empty)
    val index: StateFlow<AppIndex> = _index.asStateFlow()

    private val icons = ConcurrentHashMap<String, ImageBitmap>()
    private val _iconVersion = MutableStateFlow(0)
    val iconVersion: StateFlow<Int> = _iconVersion.asStateFlow()

    @Volatile
    private var infosByKey: Map<String, LauncherActivityInfo> = emptyMap()

    @Volatile
    private var knownProfileSerials: List<Long> = emptyList()

    @Volatile
    private var profileLoadFailed: Boolean = false

    @Volatile
    private var iconPackPackage: String = ""

    @Volatile
    private var iconShape: IconShape = IconShape.System

    @Volatile
    private var tintedIcons: Boolean = false

    @Volatile
    private var accentArgb: Int = Tuning.DefaultAccentArgb

    private var refreshJob: Job? = null
    private var iconJob: Job? = null

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle) = refresh()
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refresh()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refresh()
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
    }

    init {
        launcherApps?.registerCallback(callback)
        refresh()
    }

    fun icon(key: String): ImageBitmap? = icons[key]

    fun refresh() {
        if (launcherApps == null) return
        val token = generation.incrementAndGet()
        refreshJob?.cancel()
        refreshJob = scope.launch { load(token) }
    }

    /** Re-enumerates only when accessible profiles changed (for example a profile unlocked). */
    fun refreshIfProfilesChanged() {
        val launcherApps = launcherApps ?: return
        scope.launch {
            val current = try {
                profileHandles(launcherApps).map { it.first }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return@launch
            }
            if (profileLoadFailed || current != knownProfileSerials) refresh()
        }
    }

    /** Called when the persisted icon-pack selection changes; re-renders icons in place. */
    fun setIconPack(packageName: String?) {
        val normalized = packageName?.trim().orEmpty()
        if (normalized == iconPackPackage) return
        iconPackPackage = normalized
        rerenderIcons()
    }

    /** Called when icon shape, tint or accent changes; re-renders icons in place. */
    fun setIconAppearance(shape: IconShape, tinted: Boolean, accent: Int) {
        if (shape == iconShape && tinted == tintedIcons && accent == accentArgb) return
        iconShape = shape
        tintedIcons = tinted
        accentArgb = accent
        rerenderIcons()
    }

    private fun rerenderIcons() {
        if (infosByKey.isNotEmpty()) startIconLoad(generation.get(), forceRefresh = true)
    }

    fun close() {
        launcherApps?.unregisterCallback(callback)
        refreshJob?.cancel()
        iconJob?.cancel()
        scope.cancel()
    }

    private fun profileHandles(launcherApps: LauncherApps): List<Pair<Long, UserHandle>> {
        val handles = LinkedHashSet<UserHandle>()
        try {
            handles += launcherApps.profiles
        } catch (_: Exception) {
            // Locked or restricted profile lists fall back to the owner below.
        }
        handles += Process.myUserHandle()
        val mapped = ArrayList<Pair<Long, UserHandle>>(handles.size)
        for (handle in handles) {
            val serial = ProfileHandles.serialOf(appContext, handle) ?: continue
            mapped += serial to handle
        }
        return mapped.sortedBy { it.first }
    }

    private suspend fun load(token: Long) {
        val entries: List<AppEntry>
        val infoMap: Map<String, LauncherActivityInfo>
        val serials: List<Long>
        var failedProfile = false
        try {
            val launcherApps = launcherApps ?: return
            val profiles = profileHandles(launcherApps)
            serials = profiles.map { it.first }
            val mapped = ArrayList<AppEntry>()
            val map = HashMap<String, LauncherActivityInfo>()
            for ((serial, handle) in profiles) {
                currentCoroutineContext().ensureActive()
                val infos = try {
                    launcherApps.getActivityList(null, handle).orEmpty()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Locked/unavailable profiles are skipped; a later refresh picks them up.
                    failedProfile = true
                    emptyList()
                }
                val profileLabel = ProfileHandles.labelFor(serial)
                for (info in infos) {
                    val component = info.componentName
                    if (component.packageName == appContext.packageName) continue
                    val rawLabel = info.label?.toString()?.trim().orEmpty()
                        .ifEmpty {
                            try {
                                info.applicationInfo.loadLabel(packageManager).toString().trim()
                            } catch (_: Exception) {
                                ""
                            }
                        }
                        .ifEmpty { component.packageName }
                    val entry = AppEntry(
                        packageName = component.packageName,
                        className = component.className,
                        label = rawLabel,
                        initial = AppIndexer.initialOf(rawLabel),
                        sortKey = AppIndexer.sortKey(rawLabel),
                        firstInstallTime = info.firstInstallTime,
                        userSerial = serial,
                        profileLabel = profileLabel,
                    )
                    if (entry.key !in map) {
                        mapped += entry
                        map[entry.key] = info
                    }
                }
            }
            entries = mapped.sortedWith(
                compareBy<AppEntry> { it.sortKey }
                    .thenBy { it.packageName }
                    .thenBy { it.className }
                    .thenBy { it.userSerial },
            )
            infoMap = map
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            return
        }

        if (generation.get() != token) return
        knownProfileSerials = serials
        profileLoadFailed = failedProfile
        infosByKey = infoMap
        _index.value = AppIndex.build(entries)
        startIconLoad(token, forceRefresh = true)
    }

    private fun startIconLoad(appToken: Long, forceRefresh: Boolean = false) {
        val token = iconGeneration.incrementAndGet()
        iconJob?.cancel()
        iconJob = scope.launch { loadIcons(appToken, token, forceRefresh) }
    }

    private suspend fun loadIcons(appToken: Long, iconToken: Long, forceRefresh: Boolean) {
        val priority = DefaultFavorites.PriorityLabels
            .withIndex()
            .associate { (index, label) -> label.lowercase() to index }
        val infos = infosByKey
        val ordered = infos.entries
            .sortedWith(
                compareBy<Map.Entry<String, LauncherActivityInfo>> {
                    priority[it.value.label?.toString()?.trim()?.lowercase() ?: ""] ?: Int.MAX_VALUE
                }
                    .thenBy { AppIndexer.sortKey(it.value.label?.toString().orEmpty()) }
                    .thenBy { it.value.componentName.packageName }
                    .thenBy { it.key },
            )

        val loader = IconPackLoader.load(appContext, iconPackPackage)
        if (generation.get() != appToken || iconGeneration.get() != iconToken) return

        if (forceRefresh || icons.isNotEmpty()) {
            icons.clear()
            _iconVersion.update { it + 1 }
        }

        val shape = iconShape
        val tinted = tintedIcons
        val accent = accentArgb
        val densityDpi = appContext.resources.displayMetrics.densityDpi
        for ((key, info) in ordered) {
            currentCoroutineContext().ensureActive()
            if (generation.get() != appToken || iconGeneration.get() != iconToken) return
            if (iconShape != shape || tintedIcons != tinted || accentArgb != accent) return
            val component = info.componentName
            val packed = loader?.iconFor(component.packageName, component.className)
            val bitmap = renderIcon(info, packed, densityDpi, shape, tinted, accent) ?: continue
            icons[key] = bitmap
            _iconVersion.update { it + 1 }
        }
    }

    private fun renderIcon(
        info: LauncherActivityInfo,
        packed: Drawable?,
        densityDpi: Int,
        shape: IconShape,
        tinted: Boolean,
        accentArgb: Int,
    ): ImageBitmap? {
        return try {
            val source = packed ?: info.getIcon(densityDpi) ?: return null
            val mono = if (tinted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                source is AdaptiveIconDrawable
            ) {
                try {
                    source.monochrome
                } catch (_: Exception) {
                    null
                }
            } else {
                null
            }
            val size = Tuning.IconRenderSizePx
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            if (tinted && mono != null) {
                drawTinted(canvas, mono, size, shape, accentArgb)
            } else {
                drawMasked(canvas, source, size, shape)
            }
            bitmap.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    private fun drawMasked(canvas: Canvas, drawable: Drawable, size: Int, shape: IconShape) {
        if (shape == IconShape.System) {
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            return
        }
        val inset = size * Tuning.IconShapeMaskInsetFraction
        canvas.save()
        canvas.clipPath(shapePath(shape, size))
        drawable.setBounds(
            inset.roundToInt(),
            inset.roundToInt(),
            (size - inset).roundToInt(),
            (size - inset).roundToInt(),
        )
        drawable.draw(canvas)
        canvas.restore()
    }

    private fun drawTinted(canvas: Canvas, mono: Drawable, size: Int, shape: IconShape, accentArgb: Int) {
        val path = if (shape == IconShape.System) roundedRectPath(size, Tuning.IconTintCornerFraction) else shapePath(shape, size)
        canvas.save()
        canvas.clipPath(path)
        val alpha = (Tuning.IconTintBackgroundAlpha * 255f).roundToInt().coerceIn(0, 255)
        val bgArgb = (accentArgb and 0x00FFFFFF) or (alpha shl 24)
        canvas.drawPaint(Paint().apply { color = bgArgb })
        val glyphSize = (size * Tuning.IconTintGlyphScale).roundToInt()
        val offset = (size - glyphSize) / 2
        try {
            mono.setTint(accentArgb)
        } catch (_: Exception) {
            // Some icon-pack drawables reject tinting; keep drawing the monochrome layer.
        }
        mono.setBounds(offset, offset, offset + glyphSize, offset + glyphSize)
        mono.draw(canvas)
        canvas.restore()
    }

    private fun roundedRectPath(size: Int, cornerFraction: Float): Path {
        val inset = size * Tuning.IconShapeMaskInsetFraction
        val rect = RectF(inset, inset, size - inset, size - inset)
        val radius = rect.width() * cornerFraction
        return Path().apply {
            addRoundRect(rect, radius, radius, Path.Direction.CW)
        }
    }

    private fun shapePath(shape: IconShape, size: Int): Path {
        val inset = size * Tuning.IconShapeMaskInsetFraction
        val rect = RectF(inset, inset, size - inset, size - inset)
        val path = Path()
        when (shape) {
            IconShape.System -> path.addRect(rect, Path.Direction.CW)
            IconShape.RoundedSquare -> {
                val radius = rect.width() * Tuning.IconShapeRoundedCornerFraction
                path.addRoundRect(rect, radius, radius, Path.Direction.CW)
            }
            IconShape.Circle -> path.addOval(rect, Path.Direction.CW)
            IconShape.Squircle -> {
                val cx = rect.centerX()
                val cy = rect.centerY()
                val a = rect.width() / 2f
                val b = rect.height() / 2f
                val n = Tuning.IconShapeSquircleExponent.toDouble()
                val exponent = 2.0 / n
                val segments = Tuning.IconShapeSquircleSegments
                for (i in 0 until segments) {
                    val angle = 2.0 * Math.PI * i / segments
                    val c = cos(angle)
                    val s = sin(angle)
                    val x = cx + a * Math.signum(c).toFloat() * abs(c).toFloat().pow(exponent.toFloat())
                    val y = cy + b * Math.signum(s).toFloat() * abs(s).toFloat().pow(exponent.toFloat())
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
        }
        return path
    }
}
