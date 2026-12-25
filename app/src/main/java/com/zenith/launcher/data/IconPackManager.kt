package com.zenith.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.drawable.Drawable
import androidx.compose.runtime.Immutable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class InstalledIconPack(
    val packageName: String,
    val label: String,
)

/**
 * Discovers installed Android Icon Packs (ADW / Nova / Apex / Lawnchair compatible)
 * and parses their `appfilter.xml` mappings to resolve custom drawables per component.
 */
class IconPackManager(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager

    // Cached component -> drawable resource name maps per icon pack package
    private val packMaps = ConcurrentHashMap<String, Map<String, String>>()
    private val packResources = ConcurrentHashMap<String, Resources>()

    fun discoverInstalledIconPacks(): List<InstalledIconPack> {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.anddoes.launcher.THEME",
            "com.gau.go.launcherex.theme",
        )
        val found = linkedMapOf<String, InstalledIconPack>()
        for (action in actions) {
            val intent = Intent(action)
            val resolved = runCatching {
                packageManager.queryIntentActivities(intent, PackageManager.GET_META_DATA)
            }.getOrDefault(emptyList())
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || pkg in found) continue
                val label = runCatching {
                    info.loadLabel(packageManager)?.toString()?.trim().orEmpty()
                }.getOrDefault("").ifEmpty { pkg.substringAfterLast('.') }
                found[pkg] = InstalledIconPack(packageName = pkg, label = label)
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun loadIconForComponent(packPackage: String, component: ComponentName): Drawable? {
        if (packPackage.isBlank()) return null
        val res = getPackResources(packPackage) ?: return null
        val map = getPackMapping(packPackage, res)
        if (map.isEmpty()) return null

        val fullKey = "ComponentInfo{${component.packageName}/${component.className}}"
        val shortClass = if (component.className.startsWith(component.packageName)) {
            component.className.removePrefix(component.packageName)
        } else {
            component.className
        }
        val shortKey = "ComponentInfo{${component.packageName}/$shortClass}"

        val drawableName = map[fullKey]
            ?: map[shortKey]
            ?: map[component.packageName]
            ?: return null

        val resId = res.getIdentifier(drawableName, "drawable", packPackage)
        if (resId == 0) return null
        return runCatching { res.getDrawable(resId, null) }.getOrNull()
    }

    fun clearCache() {
        packMaps.clear()
        packResources.clear()
    }

    private fun getPackResources(packPackage: String): Resources? {
        packResources[packPackage]?.let { return it }
        return runCatching {
            val res = packageManager.getResourcesForApplication(packPackage)
            packResources[packPackage] = res
            res
        }.getOrNull()
    }

    private fun getPackMapping(packPackage: String, res: Resources): Map<String, String> {
        packMaps[packPackage]?.let { return it }
        val parsed = linkedMapOf<String, String>()

        // 1. Try res/xml/appfilter.xml
        val xmlId = res.getIdentifier("appfilter", "xml", packPackage)
        if (xmlId != 0) {
            runCatching {
                res.getXml(xmlId).use { parser ->
                    parseAppFilter(parser, parsed)
                }
            }
        }

        // 2. Fallback to assets/appfilter.xml
        if (parsed.isEmpty()) {
            runCatching {
                res.assets.open("appfilter.xml").use { input ->
                    val factory = XmlPullParserFactory.newInstance()
                    factory.isNamespaceAware = false
                    val parser = factory.newPullParser()
                    parser.setInput(input, "UTF-8")
                    parseAppFilter(parser, parsed)
                }
            }
        }

        packMaps[packPackage] = parsed
        return parsed
    }

    private fun parseAppFilter(parser: XmlPullParser, out: MutableMap<String, String>) {
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "item") {
                val component = parser.getAttributeValue(null, "component")?.trim().orEmpty()
                val drawable = parser.getAttributeValue(null, "drawable")?.trim().orEmpty()
                if (component.isNotEmpty() && drawable.isNotEmpty()) {
                    out[component] = drawable
                    // Also index by package prefix as fallback if not yet present
                    val inner = component.removePrefix("ComponentInfo{").removeSuffix("}")
                    val pkg = inner.substringBefore('/', "")
                    if (pkg.isNotEmpty() && pkg !in out) {
                        out[pkg] = drawable
                    }
                }
            }
            event = parser.next()
        }
    }
}
