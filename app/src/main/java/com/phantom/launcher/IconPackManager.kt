package com.phantom.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class IconPack(val packageName: String, val label: String)

class IconPackManager(private val context: Context) {
    private val pm = context.packageManager
    private val appFilterCache = ConcurrentHashMap<String, Map<String, String>>()
    private val iconCache = ConcurrentHashMap<String, Drawable>()

    fun findPacks(): List<IconPack> {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "org.adw.launcher.icons.ACTION",
            "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME"
        )
        val found = linkedMapOf<String, IconPack>()
        actions.forEach { action ->
            val intent = android.content.Intent(action)
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, PackageManager.MATCH_ALL).forEach { info ->
                val pkg = info.activityInfo?.packageName ?: return@forEach
                val label = try { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (_: Exception) { pkg }
                found[pkg] = IconPack(pkg, label)
            }
        }
        return found.values.sortedBy { it.label.lowercase(Locale.ROOT) }
    }

    fun loadIcon(packPackage: String, component: ComponentName): Drawable? {
        val cacheKey = packPackage + "|" + component.flattenToString()
        iconCache[cacheKey]?.let { return it }
        val resources = try { pm.getResourcesForApplication(packPackage) } catch (_: Exception) { return null }
        val mappings = parseAppFilter(packPackage)
        val mapping = mappings[component.flattenToString()] ?: mappings[component.packageName] ?: return null
        val id = resources.getIdentifier(mapping, "drawable", packPackage).takeIf { it != 0 }
            ?: resources.getIdentifier(mapping, "mipmap", packPackage)
        if (id == 0) return null
        return try { resources.getDrawable(id, null).also { iconCache[cacheKey] = it } } catch (_: Exception) { null }
    }

    private fun parseAppFilter(packPackage: String): Map<String, String> {
        appFilterCache[packPackage]?.let { return it }
        val resources = try { pm.getResourcesForApplication(packPackage) } catch (_: Exception) { return emptyMap() }
        val xmlId = resources.getIdentifier("appfilter", "xml", packPackage)
        if (xmlId == 0) return emptyMap()
        val result = mutableMapOf<String, String>()
        try {
            resources.getXml(xmlId).use { parser ->
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG && parser.name == "item") {
                        val component = parser.getAttributeValue(null, "component")
                        val drawable = parser.getAttributeValue(null, "drawable")
                        if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                            val normalized = component
                                .removePrefix("ComponentInfo{")
                                .removeSuffix("}")
                            result[normalized] = drawable
                        }
                    }
                    event = parser.next()
                }
            }
        } catch (_: Exception) { }
        appFilterCache[packPackage] = result
        return result
    }
}
