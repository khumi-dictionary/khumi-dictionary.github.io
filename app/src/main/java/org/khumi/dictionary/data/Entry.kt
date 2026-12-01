package org.khumi.dictionary.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/** One numbered meaning of a word, as in an Oxford-style entry. */
data class Sense(
    val pos: String = "",
    val en: String = "",
    val my: String = "",
    val de: String = "",
    val th: String = "",
    val ja: String = "",
    val ko: String = "",
    val zh: String = "",
    val ms: String = "",
    val hi: String = "",
    val bn: String = "",
    val tr: String = "",
    val vi: String = "",
    val no: String = "",
    val es: String = "",
    val ar: String = "",
    val fr: String = "",
    val ru: String = "",
    val ur: String = "",
    val lus: String = "",
    val cnh: String = "",
    val ksw: String = "",
    val ex: String = "",
    val exTr: String = "",
    /** The example sentence in more languages, one "Language: text" per line. */
    val exMore: String = "",
) {
    operator fun get(key: String): String = when (key) {
        "pos" -> pos; "en" -> en; "my" -> my; "de" -> de; "th" -> th
        "ja" -> ja; "ko" -> ko; "zh" -> zh; "ms" -> ms; "hi" -> hi; "bn" -> bn; "tr" -> tr; "vi" -> vi; "no" -> no; "es" -> es; "ar" -> ar; "fr" -> fr; "ru" -> ru; "ur" -> ur; "lus" -> lus; "cnh" -> cnh; "ksw" -> ksw
        "ex" -> ex; "exTr" -> exTr; "exMore" -> exMore
        else -> ""
    }

    fun with(key: String, value: String): Sense = when (key) {
        "pos" -> copy(pos = value); "en" -> copy(en = value); "my" -> copy(my = value)
        "de" -> copy(de = value); "th" -> copy(th = value); "ja" -> copy(ja = value)
        "ko" -> copy(ko = value); "zh" -> copy(zh = value); "ms" -> copy(ms = value)
        "hi" -> copy(hi = value); "bn" -> copy(bn = value); "lus" -> copy(lus = value)
        "cnh" -> copy(cnh = value); "tr" -> copy(tr = value); "vi" -> copy(vi = value); "no" -> copy(no = value)
        "es" -> copy(es = value); "ar" -> copy(ar = value); "fr" -> copy(fr = value); "ru" -> copy(ru = value); "ur" -> copy(ur = value)
        "ksw" -> copy(ksw = value); "ex" -> copy(ex = value)
        "exTr" -> copy(exTr = value); "exMore" -> copy(exMore = value)
        else -> this
    }

    /** True when nothing but the part of speech is filled in. */
    val isBlank: Boolean get() = KEYS.filter { it != "pos" }.all { get(it).isBlank() }

    fun toMap(): Map<String, String> = KEYS.associateWith { get(it) }

    companion object {
        val KEYS = listOf("pos", "en", "my", "de", "th", "ja", "ko", "zh", "ms", "hi", "bn", "tr", "vi", "no", "es", "ar", "fr", "ru", "ur", "lus", "cnh", "ksw", "ex", "exTr", "exMore")
        fun fromMap(m: Map<*, *>): Sense = KEYS.fold(Sense()) { s, k -> s.with(k, (m[k] as? String).orEmpty()) }
        fun fromJson(o: JSONObject): Sense = KEYS.fold(Sense()) { s, k -> s.with(k, o.optString(k)) }
    }
}

/** The extra languages shown under each meaning. */
data class Lang(val key: String, val english: String, val native: String, val tag: String)

val OTHER_LANGS = listOf(
    Lang("de", "German", "Deutsch", "de"),
    Lang("th", "Thai", "ไทย", "th"),
    Lang("ja", "Japanese", "日本語", "ja"),
    Lang("ko", "Korean", "한국어", "ko"),
    Lang("zh", "Chinese", "中文", "zh-Hans"),
    Lang("ms", "Malay", "Bahasa Melayu", "ms"),
    Lang("hi", "Hindi", "हिन्दी", "hi"),
    Lang("bn", "Bengali", "বাংলা", "bn"),
    Lang("tr", "Turkish", "Türkçe", "tr"),
    Lang("vi", "Vietnamese", "Tiếng Việt", "vi"),
    Lang("no", "Norwegian", "Norsk", "nb"),
    Lang("es", "Spanish", "Español", "es"),
    Lang("ar", "Arabic", "العربية", "ar"),
    Lang("fr", "French", "Français", "fr"),
    Lang("ru", "Russian", "Русский", "ru"),
    Lang("ur", "Urdu", "اردو", "ur"),
    Lang("lus", "Mizo", "Mizo ṭawng", "lus"),
    Lang("cnh", "Lai", "Laiholh", "cnh"),
    Lang("ksw", "Kayin", "ကညီကျိာ်", "ksw"),
)

val PARTS_OF_SPEECH = listOf(
    "noun" to "နာမ်", "pronoun" to "နာမ်စား", "verb" to "ကြိယာ", "adjective" to "နာမဝိသေသန",
    "adverb" to "ကြိယာဝိသေသန", "postposition" to "ဝိဘတ်", "conjunction" to "သမ္ဗန္ဓ",
    "particle" to "ပစ္စည်း", "classifier" to "မျိုးပြ", "numeral" to "ဂဏန်း",
    "interjection" to "အာမေဍိတ်", "phrase" to "စကားစု",
)
val POS_BURMESE = PARTS_OF_SPEECH.toMap()

/** One dictionary entry: a Khumi headword with pronunciation, numbered meanings and notes. */
data class Entry(
    val id: String = "",
    val headword: String = "",
    val ipa: String = "",
    val variants: String = "",
    val senses: List<Sense> = emptyList(),
    val origin: String = "",
    val usage: String = "",
    val related: String = "",
    /** Path of a Khumi pronunciation recording on the website, e.g. "audio/day-monday.mp3". */
    val audio: String = "",
    val updatedAt: Long = 0L,
) {
    /** The fields stored in the shared database. */
    fun toMap(): Map<String, Any> = mapOf(
        "headword" to headword, "ipa" to ipa, "variants" to variants,
        "senses" to senses.map { it.toMap() },
        "origin" to origin, "usage" to usage, "related" to related, "audio" to audio,
    )

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("headword", headword).put("ipa", ipa).put("variants", variants)
        .put("senses", JSONArray().also { a -> senses.forEach { s -> a.put(JSONObject(s.toMap())) } })
        .put("origin", origin).put("usage", usage).put("related", related).put("audio", audio).put("updatedAt", updatedAt)

    companion object {
        fun fromMap(id: String, m: Map<String, Any?>, updatedAt: Long): Entry = Entry(
            id = id,
            headword = (m["headword"] as? String).orEmpty(),
            ipa = (m["ipa"] as? String).orEmpty(),
            variants = (m["variants"] as? String).orEmpty(),
            senses = (m["senses"] as? List<*>).orEmpty().mapNotNull { (it as? Map<*, *>)?.let { Sense.fromMap(it) } },
            origin = (m["origin"] as? String).orEmpty(),
            usage = (m["usage"] as? String).orEmpty(),
            related = (m["related"] as? String).orEmpty(),
            audio = (m["audio"] as? String).orEmpty(),
            updatedAt = updatedAt,
        )

        fun fromJson(o: JSONObject): Entry {
            val arr = o.optJSONArray("senses") ?: JSONArray()
            return Entry(
                id = o.optString("id"),
                headword = o.optString("headword"),
                ipa = o.optString("ipa"),
                variants = o.optString("variants"),
                senses = (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { Sense.fromJson(it) } },
                origin = o.optString("origin"),
                usage = o.optString("usage"),
                related = o.optString("related"),
                audio = o.optString("audio"),
                updatedAt = o.optLong("updatedAt"),
            )
        }
    }
}

/** One everyday phrase from the phrase book (app/src/main/assets/phrases.json). */
data class Phrase(val id: String, val km: String, val en: String, val my: String, val more: List<Pair<String, String>> = emptyList(), val audio: String = "")

/** Other languages a phrase may carry, in display order: JSON key to label. */
val PHRASE_LANGS = listOf(
    "de" to "German", "th" to "Thai", "ja" to "Japanese", "ko" to "Korean", "zh" to "Chinese",
    "ms" to "Malay", "hi" to "Hindi", "bn" to "Bengali", "tr" to "Turkish", "vi" to "Vietnamese", "no" to "Norwegian", "es" to "Spanish", "ar" to "Arabic", "fr" to "French", "ru" to "Russian", "ur" to "Urdu", "lus" to "Mizo", "cnh" to "Lai", "ksw" to "Kayin",
)

object Phrases {
    fun load(context: Context): List<Phrase> = try {
        val arr = JSONArray(context.assets.open("phrases.json").bufferedReader().use { it.readText() })
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Phrase(o.optString("id"), o.optString("km"), o.optString("en"), o.optString("my"),
                PHRASE_LANGS.map { (k, label) -> label to o.optString(k) }.filter { it.second.isNotBlank() },
                o.optString("audio").takeIf { Regex("^audio/[A-Za-z0-9._-]+$").matches(it) }.orEmpty())
        }.filter { it.km.isNotBlank() }
    } catch (e: Exception) {
        emptyList()
    }
}

/** The starter words shipped inside the app (app/src/main/assets/seed.json). */
object Seed {
    fun load(context: Context): List<Entry> = try {
        val arr = JSONArray(context.assets.open("seed.json").bufferedReader().use { it.readText() })
        (0 until arr.length()).map { Entry.fromJson(arr.getJSONObject(it)) }.filter { it.headword.isNotBlank() }
    } catch (e: Exception) {
        emptyList()
    }
}

interface DictionaryRepository {
    /** True when entries are shared with everyone through Firebase. */
    val isShared: Boolean

    /** All entries, updated live whenever someone adds or edits a word. */
    val entries: Flow<List<Entry>>

    /** Adds a new entry or updates an existing one. */
    suspend fun save(entry: Entry, isNew: Boolean, onError: (Throwable) -> Unit)

    /** Makes sure the starter words are present. */
    suspend fun ensureSeeded(seed: List<Entry>)
}
