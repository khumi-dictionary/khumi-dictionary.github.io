package org.khumi.dictionary.data

/** One dictionary entry: a Khumi headword with its Burmese and English meanings. */
data class Entry(
    val id: String = "",
    val khumi: String = "",
    val burmese: String = "",
    val english: String = "",
    val note: String = "",
    val updatedAt: Long = 0L,
)

interface DictionaryRepository {
    /** True when entries are shared with everyone through Firebase. */
    val isShared: Boolean

    /** All entries, updated live whenever someone adds or edits a word. */
    val entries: kotlinx.coroutines.flow.Flow<List<Entry>>

    /** Adds a new entry (empty id) or updates an existing one. */
    suspend fun save(entry: Entry, onError: (Throwable) -> Unit)
}
