package dev.omega24.scree

import org.json.JSONArray
import org.json.JSONObject

/** One row of the home screen. [id] is unique in a layout. */
sealed interface Item {
    val id: String

    data object Clock : Item {
        override val id = "clock"
    }

    /** [key] is an [App.key]. */
    data class Pin(val key: String) : Item {
        override val id = "app:$key"
    }

    /** [apps] are app keys in order. */
    data class Group(val uid: String, val name: String, val apps: List<String>) : Item {
        override val id = "group:$uid"
    }

    data class Widget(val widgetId: Int, val heightDp: Int) : Item {
        override val id = "widget:$widgetId"
    }
}

/**
 * Everything the user sets up. Immutable: each change is a copy. [names] maps app keys to custom names, [iconPack] is a
 * package name or null for the system icons, and %s in [searchUrl] is the query. Without [black] the home screen shows
 * the wallpaper.
 */
data class Layout(
    val items: List<Item> = listOf(Item.Clock),
    val hidden: Set<String> = emptySet(),
    val names: Map<String, String> = emptyMap(),
    val iconPack: String? = null,
    val textSp: Int = 17,
    val black: Boolean = true,
    val counts: Boolean = true,
    val searchUrl: String = DEFAULT_SEARCH_URL
) {
    fun move(from: Int, to: Int): Layout = copy(items = items.toMutableList().apply { add(to, removeAt(from)) })

    fun toggle(item: Item): Layout = copy(items = if (item in items) items - item else items + item)

    fun remove(id: String): Layout = copy(items = items.filter { it.id != id })

    fun replace(item: Item): Layout = copy(items = items.map { if (it.id == item.id) item else it })

    fun hide(key: String): Layout = copy(hidden = hidden + key).remove(Item.Pin(key).id)

    fun rename(key: String, name: String): Layout =
        copy(names = if (name.isBlank()) names - key else names + (key to name.trim()))

    val widgetIds: Set<Int> get() = items.filterIsInstance<Item.Widget>().map { it.widgetId }.toSet()

    companion object {
        const val DEFAULT_SEARCH_URL = "https://duckduckgo.com/?q=%s"
        val TEXT_SIZES = listOf(15, 17, 20)
    }
}

fun Item.Group.toggle(key: String): Item.Group = copy(apps = if (key in apps) apps - key else apps + key)

private const val VERSION = 1

fun encode(layout: Layout): String = JSONObject()
    .put("version", VERSION)
    .put("items", JSONArray(layout.items.map(::encodeItem)))
    .put("hidden", JSONArray(layout.hidden))
    .put("names", JSONObject(layout.names))
    .put("iconPack", layout.iconPack)
    .put("textSp", layout.textSp)
    .put("black", layout.black)
    .put("counts", layout.counts)
    .put("searchUrl", layout.searchUrl)
    .toString(2)

private fun encodeItem(item: Item): JSONObject = when (item) {
    Item.Clock -> JSONObject().put("type", "clock")

    is Item.Pin -> JSONObject().put("type", "app").put("key", item.key)

    is Item.Group -> JSONObject().put("type", "group").put("uid", item.uid).put("name", item.name)
        .put("apps", JSONArray(item.apps))

    is Item.Widget -> JSONObject().put("type", "widget").put("widgetId", item.widgetId).put("heightDp", item.heightDp)
}

/** Throws JSONException or IllegalArgumentException when [text] is not a layout this version can read. */
fun decode(text: String): Layout {
    val json = JSONObject(text)
    require(json.getInt("version") == VERSION) { "unknown layout version" }
    val names = json.getJSONObject("names")
    return Layout(
        items = json.getJSONArray("items").map { decodeItem(getJSONObject(it)) }.distinctBy { it.id },
        hidden = json.getJSONArray("hidden").map { getString(it) }.toSet(),
        names = names.keys().asSequence().associateWith { names.getString(it) },
        iconPack = if (json.has("iconPack")) json.getString("iconPack") else null,
        textSp = json.getInt("textSp").coerceIn(Layout.TEXT_SIZES.first(), Layout.TEXT_SIZES.last()),
        black = json.getBoolean("black"),
        counts = json.getBoolean("counts"),
        searchUrl = json.getString("searchUrl")
    )
}

private fun decodeItem(json: JSONObject): Item = when (val type = json.getString("type")) {
    "clock" -> Item.Clock

    "app" -> Item.Pin(json.getString("key"))

    "group" -> Item.Group(
        json.getString("uid"),
        json.getString("name"),
        json.getJSONArray("apps").map { getString(it) }.distinct()
    )

    "widget" -> Item.Widget(json.getInt("widgetId"), json.getInt("heightDp").coerceIn(WIDGET_HEIGHTS))

    else -> throw IllegalArgumentException("unknown item type $type")
}

val WIDGET_HEIGHTS = 56..720

private inline fun <T> JSONArray.map(read: JSONArray.(Int) -> T): List<T> = List(length()) { read(it) }
