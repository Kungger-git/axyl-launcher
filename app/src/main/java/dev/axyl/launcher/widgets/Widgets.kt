package dev.axyl.launcher.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import dev.axyl.launcher.Tuning
import java.util.Locale

data class WidgetProviderOption(
    val component: ComponentName,
    val label: String,
    val packageName: String,
    val minWidthDp: Int,
    val minHeightDp: Int,
) {
    val spanLabel: String
        get() {
            val columns = ((minWidthDp + Tuning.WidgetCellStepDp) / Tuning.WidgetCellSizeDp).coerceAtLeast(1)
            val rows = ((minHeightDp + Tuning.WidgetCellStepDp) / Tuning.WidgetCellSizeDp).coerceAtLeast(1)
            return "${columns}x${rows}"
        }
}

data class PinnedWidgetInfo(
    val id: Int,
    val label: String,
    val packageName: String,
    val minHeightDp: Int,
    val available: Boolean,
    val minWidthDp: Int = 0,
    val canConfigure: Boolean = false,
) {
    val subtitle: String
        get() = if (available) packageName else "Provider removed — remove this widget"
    val compact: Boolean
        get() = available && WidgetSizing.isCompact(minWidthDp, minHeightDp)
}

/** Pure widget slot sizing rules shared by the Widgets panel and Move Widget page. */
object WidgetSizing {
    fun isCompact(minWidthDp: Int, minHeightDp: Int): Boolean =
        minWidthDp <= Tuning.WidgetCompactMinThresholdDp &&
            minHeightDp <= Tuning.WidgetCompactMinThresholdDp

    fun hostHeightDp(minHeightDp: Int): Float =
        minHeightDp.coerceIn(Tuning.WidgetMinHostHeightDp, Tuning.WidgetMaxHostHeightDp).toFloat()
}

/**
 * Owns Axyl's single AppWidgetHost, allocation/binding helpers and a readable provider list.
 * Widget IDs are persisted by SettingsRepository; the host only creates and updates views.
 */
class WidgetHostManager(context: Context) {
    private val appContext = context.applicationContext
    private val appWidgetManager = AppWidgetManager.getInstance(appContext)
    private val host = AppWidgetHost(appContext, Tuning.WidgetHostId)
    private val views = HashMap<Int, AppWidgetHostView>()

    fun start() {
        try {
            host.startListening()
        } catch (_: Exception) {
            // Host can fail to start in restricted profiles; the rest of the launcher still works.
        }
    }

    fun stop() {
        try {
            host.stopListening()
        } catch (_: Exception) {
            // Already stopped.
        }
    }

    fun allocateId(): Int = try {
        host.allocateAppWidgetId()
    } catch (_: Exception) {
        -1
    }

    fun deleteId(id: Int) {
        views.remove(id)
        try {
            host.deleteAppWidgetId(id)
        } catch (_: Exception) {
            // Already released.
        }
    }

    fun bind(id: Int, component: ComponentName): Boolean = try {
        appWidgetManager.bindAppWidgetIdIfAllowed(id, component)
    } catch (_: Exception) {
        false
    }

    fun providerInfo(id: Int): AppWidgetProviderInfo? = try {
        appWidgetManager.getAppWidgetInfo(id)
    } catch (_: Exception) {
        null
    }

    fun isBound(id: Int): Boolean = providerInfo(id) != null

    fun createView(id: Int): AppWidgetHostView? {
        views[id]?.let { return it }
        val info = providerInfo(id) ?: return null
        return try {
            host.createView(appContext, id, info).also { views[id] = it }
        } catch (_: Exception) {
            null
        }
    }

    fun describe(id: Int): PinnedWidgetInfo {
        val info = providerInfo(id)
            ?: return PinnedWidgetInfo(id, "Unavailable widget", "", Tuning.WidgetMinHostHeightDp, false)
        val label = try {
            info.loadLabel(appContext.packageManager)?.toString().orEmpty()
        } catch (_: Exception) {
            ""
        }.ifBlank { info.provider.packageName }
        return PinnedWidgetInfo(
            id = id,
            label = label,
            packageName = info.provider.packageName,
            minHeightDp = WidgetSizing.hostHeightDp(info.minHeight).toInt(),
            available = true,
            minWidthDp = info.minWidth,
            canConfigure = info.configure != null,
        )
    }

    /**
     * Re-applies the host view after a provider's configure activity returned RESULT_OK.
     * Passing null RemoteViews asks AppWidgetHostView to reload the provider's current views.
     */
    fun refresh(id: Int) {
        val view = views[id] ?: return
        try {
            view.updateAppWidget(null)
        } catch (_: Exception) {
            // Provider removed or host detached; next describe handles it.
        }
    }

    /** Intent that opens the provider's own configuration screen, or null when it needs none. */
    fun configureIntent(id: Int): Intent? {
        val info = providerInfo(id) ?: return null
        val configure = info.configure ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configure
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        }
    }

    companion object {
        fun listProviders(context: Context): List<WidgetProviderOption> {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val pm = app.packageManager
            val result = ArrayList<WidgetProviderOption>()
            val providers = try {
                manager.installedProviders
            } catch (_: Exception) {
                emptyList()
            }
            for (info in providers) {
                if (info.widgetCategory != 0 &&
                    (info.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) == 0
                ) {
                    continue
                }
                val label = try {
                    info.loadLabel(pm)?.toString().orEmpty()
                } catch (_: Exception) {
                    ""
                }.ifBlank { info.provider.packageName }
                result += WidgetProviderOption(
                    component = info.provider,
                    label = label,
                    packageName = info.provider.packageName,
                    minWidthDp = info.minWidth,
                    minHeightDp = info.minHeight,
                )
            }
            return result.sortedWith { a, b ->
                val byLabel = a.label.compareTo(b.label, ignoreCase = true)
                if (byLabel != 0) byLabel
                else a.packageName.compareTo(b.packageName, ignoreCase = true)
            }
        }

        /** Duplicate "Label" and "com.pkg" pairs kept compact for placeholders. */
        fun providerSummary(option: WidgetProviderOption): String =
            String.format(Locale.US, "%s · %s", option.packageName, option.spanLabel)
    }
}

/** Pure list operations for Move Widget, also covered by unit tests. */
object WidgetOrder {
    fun move(ids: List<Int>, id: Int, delta: Int): List<Int> {
        val from = ids.indexOf(id)
        if (from < 0) return ids
        val to = (from + delta).coerceIn(0, ids.lastIndex)
        if (to == from) return ids
        val mutable = ids.toMutableList()
        mutable.removeAt(from)
        mutable.add(to, id)
        return mutable
    }
}
