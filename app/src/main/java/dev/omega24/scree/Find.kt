package dev.omega24.scree

import java.net.URLEncoder
import java.text.Normalizer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

private val ACCENTS = Regex("\\p{Mn}+")

/** Lower case without accents, for sorting and search. */
fun fold(text: String): String = ACCENTS.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase()

/** The letter an app is listed under. Everything that is not a letter is under '#'. */
fun letterOf(folded: String): Char = folded.firstOrNull()?.takeIf { it.isLetter() }?.uppercaseChar() ?: '#'

/** How well [folded] fits the folded [query]: lower is better, null is no match. */
fun rank(folded: String, query: String): Int? {
    val words = folded.split(' ', '-', '.', '_').filter { it.isNotEmpty() }
    return when {
        folded.startsWith(query) -> 0
        words.any { it.startsWith(query) } -> 1
        words.joinToString("") { it.take(1) }.startsWith(query) -> 2
        query in folded -> 3
        else -> null
    }
}

/** Matches for [query], best first. [apps] is sorted, and equal ranks keep that order. */
fun <T> find(apps: List<T>, query: String, folded: (T) -> String): List<T> {
    val q = fold(query.trim())
    return apps.mapNotNull { app -> rank(folded(app), q)?.let { it to app } }.sortedBy { it.first }.map { it.second }
}

/** Puts [query] into [template] at %s, or at its end. */
fun searchUrl(template: String, query: String): String {
    val q = URLEncoder.encode(query.trim(), "UTF-8")
    return if ("%s" in template) template.replace("%s", q) else template + q
}

/** The slot of [count] equal slots over [height] that [y] is in. A finger past an end stays on the last slot. */
fun slotAt(y: Float, height: Float, count: Int): Int =
    if (height <= 0f) 0 else (y / height * count).toInt().coerceIn(0, count - 1)

/**
 * Where a [band] of letters starts so that it is under the finger at [y]. It moves from [top] only as far as it must,
 * and stays between 0 and [lowest].
 */
fun follow(top: Float, y: Float, band: Float, lowest: Float): Float =
    top.coerceIn(y - band, y).coerceIn(0f, lowest.coerceAtLeast(0f))

/** How far a letter leans away from the edge: 1 at the finger, 0 from [reach] on, smooth between. */
fun lean(distance: Float, reach: Float): Float =
    if (abs(distance) >= reach) 0f else (cos(distance / reach * PI.toFloat()) + 1f) / 2f
