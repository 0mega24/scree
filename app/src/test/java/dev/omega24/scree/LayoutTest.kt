package dev.omega24.scree

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** The layout file holds the user's whole setup, so its format is tested. */
class LayoutTest {
    private val full = Layout(
        items = listOf(
            Item.Widget(7, 160),
            Item.Clock,
            Item.Pin("a/a.Main#0"),
            Item.Group("x1", "Chat \"now\"", listOf("b/b.Main#0", "b/b.Main#10"))
        ),
        hidden = setOf("c/c.Main#0"),
        names = mapOf("a/a.Main#0" to "Été"),
        iconPack = "some.pack",
        textSp = 20,
        black = false,
        counts = false,
        searchUrl = "https://example.org/%s"
    )

    @Test
    fun `a saved layout reads back the same`() {
        assertEquals(full, decode(encode(full)))
        assertEquals(Layout(), decode(encode(Layout())))
    }

    @Test
    fun `text that is no layout is refused`() {
        val newer = encode(full).replace("\"version\": 1", "\"version\": 2")
        val unknown = encode(full).replace("\"clock\"", "\"moon\"")
        for (text in listOf("", "{}", "[]", newer, unknown)) assertThrows(text, Exception::class.java) { decode(text) }
    }

    @Test
    fun `hiding an app takes it off home, and only it`() {
        val hidden = full.hide("a/a.Main#0")
        assertEquals(full.items - Item.Pin("a/a.Main#0"), hidden.items)
        assertEquals(setOf("c/c.Main#0", "a/a.Main#0"), hidden.hidden)
    }
}
