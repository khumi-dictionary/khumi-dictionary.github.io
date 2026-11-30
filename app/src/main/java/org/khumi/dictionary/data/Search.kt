package org.khumi.dictionary.data

import java.text.Normalizer

/**
 * Search across all eight languages at once: Khumi, Burmese, English, German,
 * Thai, Japanese, Korean and Chinese.
 *
 * Text is normalised before comparing: Unicode NFC, lower case, zero-width
 * characters removed and Latin accent marks ignored (so "a" also finds "ä").
 * Burmese and Thai vowel signs are kept, because they change the meaning.
 */
object Search {
    private val latinMarks = Regex("[\\u0300-\\u036F]")
    private val invisible = Regex("[\\u200B\\u200C\\u200D\\uFEFF]")
    private val spaces = Regex("\\s+")
    private val separators = Regex("[,;/，；、]")
    private val listSplit = Regex("[,;]")

    fun fold(text: String): String {
        val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
        val stripped = latinMarks.replace(invisible.replace(decomposed, ""), "")
        return Normalizer.normalize(stripped, Normalizer.Form.NFC).lowercase().trim().replace(spaces, " ")
    }

    fun splitList(text: String): List<String> = text.split(listSplit).map { it.trim() }.filter { it.isNotEmpty() }

    /** The letter tab an entry belongs to: the first letter of its headword. */
    fun initial(e: Entry): String {
        val k = fold(e.headword)
        if (k.isEmpty()) return "#"
        return String(Character.toChars(k.codePointAt(0))).uppercase()
    }

    private val byHeadword = compareBy<Entry>({ fold(it.headword) }, { it.id })

    /** Best matches first: headword, then exact meanings, then meanings that start with or contain the query. */
    fun search(entries: List<Entry>, query: String, letter: String): List<Entry> {
        val q = fold(query)
        if (q.isEmpty()) {
            return entries.filter { letter.isEmpty() || initial(it) == letter }.sortedWith(byHeadword)
        }
        return entries
            .mapNotNull { e -> score(e, q)?.let { s -> s to e } }
            .sortedWith(compareBy<Pair<Int, Entry>>({ it.first }, { fold(it.second.headword) }))
            .map { it.second }
    }

    private fun score(e: Entry, q: String): Int? {
        val hw = fold(e.headword)
        val variants = splitList(e.variants).map { fold(it) }
        if (hw == q || q in variants) return 0
        if (hw.startsWith(q) || variants.any { it.startsWith(q) }) return 1
        var best = 9
        for (s in e.senses) {
            for (key in listOf("en", "my") + OTHER_LANGS.map { it.key }) {
                val whole = fold(s[key])
                if (whole.isEmpty()) continue
                val parts = listOf(whole) + separators.split(whole).map { it.trim() }.filter { it.isNotEmpty() }
                best = when {
                    parts.any { it == q } -> minOf(best, 2)
                    parts.any { it.startsWith(q) } -> minOf(best, 3)
                    whole.contains(q) -> minOf(best, 4)
                    else -> best
                }
            }
        }
        if (best == 9 && hw.contains(q)) best = 5
        if (best == 9 && e.senses.any { fold(it.ex + " " + it.exTr).contains(q) }) best = 6
        if (best == 9 && fold(e.origin + " " + e.usage).contains(q)) best = 7
        return if (best == 9) null else best
    }
}
