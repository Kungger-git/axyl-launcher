package dev.axyl.launcher.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.util.Locale

/** One installed third-party icon pack discovered through the common launcher theme intents. */
data class IconPackInfo(val packageName: String, val label: String)

/** Discovers installed ADW/Nova/GO/LauncherPro-style icon packs. */
object IconPackCatalog {
    private val THEME_ACTIONS = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.teslacoilsw.launcher.THEME",
        "com.anddoes.launcher.THEME",
        "com.gau.go.launcherex.theme",
        "com.sonyericsson.home.action.THEME",
    )

    fun list(context: Context): List<IconPackInfo> {
        val pm = context.packageManager
        val found = LinkedHashMap<String, String>()
        for (action in THEME_ACTIONS) {
            val intent = Intent(action).addCategory(Intent.CATEGORY_DEFAULT)
            val resolved = try {
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            } catch (_: RuntimeException) {
                emptyList()
            }
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || pkg in found) continue
                val label = try {
                    info.loadLabel(pm).toString().trim()
                } catch (_: RuntimeException) {
                    ""
                }.ifEmpty { pkg }
                found[pkg] = label
            }
        }
        return found.map { IconPackInfo(packageName = it.key, label = it.value) }
            .sortedBy { it.label.lowercase(Locale.ROOT) }
    }
}

/**
 * Loads `appfilter.xml` from an installed icon pack and resolves icons by component first,
 * then package. Packs that ship unsupported formats simply fall back to system icons.
 */
class IconPackLoader private constructor(
    private val iconPackPackage: String,
    private val resources: Resources,
    private val componentIcons: Map<String, String>,
    private val packageIcons: Map<String, String>,
) {
    fun iconFor(appPackage: String, className: String): Drawable? {
        val drawableName = componentIcons[normalizeComponent("$appPackage/$className")]
            ?: packageIcons[appPackage]
            ?: return null
        var id = resources.getIdentifier(drawableName, "drawable", iconPackPackage)
        if (id == 0) id = resources.getIdentifier(drawableName, "mipmap", iconPackPackage)
        if (id == 0) return null
        return try {
            resources.getDrawable(id, null)
        } catch (_: RuntimeException) {
            null
        }
    }

    companion object {
        fun load(context: Context, packageName: String): IconPackLoader? {
            if (packageName.isBlank()) return null
            return try {
                val resources = context.packageManager.getResourcesForApplication(packageName)
                val appFilterId = resources.getIdentifier("appfilter", "xml", packageName)
                if (appFilterId == 0) return IconPackLoader(packageName, resources, emptyMap(), emptyMap())
                val components = HashMap<String, String>()
                val packages = HashMap<String, String>()
                val parser = resources.getXml(appFilterId)
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name.equals("item", ignoreCase = true)) {
                        val drawable = parser.getAttributeValue(null, "drawable")
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                        if (drawable != null) {
                            val component = parser.getAttributeValue(null, "component")
                                ?.trim()
                                ?.takeIf { it.isNotEmpty() }
                            if (component != null) {
                                components[normalizeComponent(component)] = drawable
                            }
                            val pkg = parser.getAttributeValue(null, "package")
                                ?.trim()
                                ?.takeIf { it.isNotEmpty() }
                            if (pkg != null) packages[pkg] = drawable
                        }
                    }
                    event = parser.next()
                }
                IconPackLoader(packageName, resources, components, packages)
            } catch (_: Exception) {
                null
            }
        }

        internal fun normalizeComponent(raw: String): String {
            var value = raw.trim()
            if (value.startsWith("ComponentInfo{", ignoreCase = true) && value.endsWith("}")) {
                value = value.substring("ComponentInfo{".length, value.length - 1)
            }
            val slash = value.indexOf('/')
            if (slash > 0) {
                val pkg = value.substring(0, slash).trim()
                var cls = value.substring(slash + 1).trim()
                if (cls.startsWith(".")) cls = pkg + cls
                value = "$pkg/$cls"
            }
            return value.lowercase(Locale.ROOT)
        }
    }
}
