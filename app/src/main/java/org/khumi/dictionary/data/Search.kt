package org.khumi.dictionary.data

import java.text.Normalizer

/**
 * Search across Khumi, Burmese and English at once.
 *
 * Text is normalised before comparing: Unicode NFC, lower case, invisible
 * zero-width characters removed, and Latin accent marks ignored (so "a" also
 * finds "á"). Burmese vowel signs and medials are kept, because they change
 * the meaning of a word.
 */
object Search {
    private val latinMarks = Regex("[\\u0300-\\u036F]")
    private val invisible = Regex("[\\u200B\\u200C\\u200D\\uFEFF]")
    private val spaces = Regex("\\s+")
    private val separators = Regex("[,;/]")

    fun fold(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        val stripped = latinMarks.replace(invisible.replace(decomposed, ""), "")
        return Normalizer.normalize(stripped, Normalizer.Form.NFC)
            .lowercase()
            .trim()
            .replace(spaces, " ")
    }

    /** Best matches first: exact word, then words starting with the query, then words containing it. */
    fun search(entries: List<Entry>, query: String): List<Entry> {
        val q = fold(query)
        if (q.isEmpty()) {
            return entries.sortedWith(compareBy<Entry>({ fold(it.khumi) }, { it.id }))
        }
        return entries
            .mapNotNull { e -> score(e, q)?.let { s -> s to e } }
            .sortedWith(compareBy<Pair<Int, Entry>>({ it.first }, { fold(it.second.khumi) }))
            .map { it.second }
    }

    private fun score(e: Entry, q: String): Int? {
        var best: Int? = null
        val fields = listOf(e.khumi, e.burmese, e.english)
        for ((index, field) in fields.withIndex()) {
            val whole = fold(field)
            if (whole.isEmpty()) continue
            // "house, home" is searchable as "house" and as "home".
            val parts = listOf(whole) + separators.split(whole).map { it.trim() }.filter { it.isNotEmpty() }
            val base = when {
                parts.any { it == q } -> 0
                parts.any { it.startsWith(q) } -> 2
                whole.contains(q) -> 4
                else -> null
            } ?: continue
            val s = base + if (index == 0) 0 else 1 // a Khumi headword match ranks slightly higher
            if (best == null || s < best) best = s
        }
        if (best == null && fold(e.note).contains(q)) best = 6
        return best
    }
}
