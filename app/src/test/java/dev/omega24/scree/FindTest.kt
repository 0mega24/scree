package dev.omega24.scree

import org.junit.Assert.assertEquals
import org.junit.Test

class FindTest {
    private val apps = listOf("Calendar", "Clock", "Électron", "Gmail", "Google Maps", "Proton Mail", "YouTube")

    @Test
    fun `search puts the closest names first`() {
        val cases = mapOf(
            "ma" to listOf("Google Maps", "Proton Mail", "Gmail"), // word starts before the middle of a word
            "gm" to listOf("Gmail", "Google Maps"), // start of the name before initials
            "el" to listOf("Électron"),
            " CL " to listOf("Clock"),
            "zz" to emptyList()
        )
        for ((query, names) in cases) assertEquals(query, names, find(apps, query, ::fold))
    }

    @Test
    fun `every y on the strip is one letter`() {
        val cases = mapOf(-50f to 0, 0f to 0, 99f to 0, 100f to 1, 999f to 9, 1000f to 9, 5000f to 9)
        for ((y, slot) in cases) assertEquals("$y", slot, slotAt(y, 1000f, 10))
    }

    @Test
    fun `the letters come to a finger outside them and stay for one inside`() {
        // finger y to band start: a band of 300 that rests at 700 on a strip of 1000
        val cases = mapOf(100f to 100f, 650f to 650f, 700f to 700f, 850f to 700f, 1200f to 700f, -20f to 0f)
        for ((y, top) in cases) assertEquals("$y", top, follow(700f, y, 300f, 700f), 0.001f)
        assertEquals(200f, follow(100f, 500f, 300f, 700f), 0.001f) // dragged down past the end of the band
    }

    @Test
    fun `letters lean most at the finger and not at all out of reach`() {
        assertEquals(1f, lean(0f, 100f), 0.001f)
        assertEquals(0.5f, lean(-50f, 100f), 0.001f)
        assertEquals(0f, lean(100f, 100f), 0.001f)
        assertEquals(0f, lean(250f, 100f), 0.001f)
    }

    @Test
    fun `web search escapes the query`() {
        assertEquals("https://a.org/?q=c%26a+%2B1&x=1", searchUrl("https://a.org/?q=%s&x=1", "c&a +1"))
        assertEquals("https://a.org/?q=hi", searchUrl("https://a.org/?q=", " hi "))
    }

    @Test
    fun `icon pack entries name components in two ways`() {
        assertEquals("a.b/a.b.Main", componentKey("ComponentInfo{a.b/.Main}"))
        assertEquals("a.b/c.Main", componentKey("ComponentInfo{a.b/c.Main}"))
        assertEquals(null, componentKey(":CALENDAR"))
    }
}
