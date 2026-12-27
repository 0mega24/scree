package dev.omega24.scree

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

private val PACK_ACTIONS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")

/** Installed icon packs: package name to label. */
fun iconPacks(context: Context): List<Pair<String, String>> = PACK_ACTIONS
    .flatMap { context.packageManager.queryIntentActivities(Intent(it), 0) }
    .distinctBy { it.activityInfo.packageName }
    .map { it.activityInfo.packageName to it.loadLabel(context.packageManager).toString() }
    .sortedBy { it.second.lowercase() }

/**
 * An icon pack in the common appfilter.xml format. Throws when the package is gone or has no readable map.
 * shortcut: apps the pack does not name keep their own icon, add iconback/iconmask when a pack needs it.
 */
// The pack names its drawables as text. Resources of another app have no R ids.
@SuppressLint("DiscouragedApi")
class IconPack(context: Context, private val packageName: String) {
    private val resources = context.packageManager.getResourcesForApplication(packageName)
    private val names: Map<String, String> = buildMap {
        val parser = parser(context)
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
            val key = componentKey(parser.getAttributeValue(null, "component") ?: continue) ?: continue
            putIfAbsent(key, parser.getAttributeValue(null, "drawable") ?: continue)
        }
    }

    fun icon(component: ComponentName): Drawable? {
        val name = names[component.flattenToString()] ?: return null
        val id = resources.getIdentifier(name, "drawable", packageName)
        return if (id == 0) null else resources.getDrawable(id, null)
    }

    private fun parser(context: Context): XmlPullParser {
        val id = resources.getIdentifier("appfilter", "xml", packageName)
        if (id != 0) return resources.getXml(id)
        return XmlPullParserFactory.newInstance().newPullParser().apply {
            setInput(context.createPackageContext(packageName, 0).assets.open("appfilter.xml"), null)
        }
    }
}

/** "ComponentInfo{pkg/.Main}" to "pkg/pkg.Main", or null for entries that name no component. */
fun componentKey(entry: String): String? {
    val (pkg, cls) = entry.removeSurrounding("ComponentInfo{", "}").split('/').takeIf { it.size == 2 } ?: return null
    if (pkg.isEmpty() || cls.isEmpty()) return null
    return if (cls.startsWith('.')) "$pkg/$pkg$cls" else "$pkg/$cls"
}
