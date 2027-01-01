package org.khumi.dictionary.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

/**
 * Offline storage used when Firebase is not configured: entries live in a JSON
 * file on the phone. The starter words are merged in on every start, so words
 * added to a new app version appear, while the person's own edits always win.
 */
class LocalRepository(context: Context, private val seed: List<Entry>) : DictionaryRepository {
    private val file = File(context.filesDir, "entries-v2.json")
    private val state = MutableStateFlow(load())

    override val isShared = false
    override val entries: Flow<List<Entry>> = state

    override suspend fun ensureSeeded(seed: List<Entry>) = Unit

    override suspend fun save(entry: Entry, isNew: Boolean, onError: (Throwable) -> Unit) {
        withContext(Dispatchers.IO) {
            val saved = entry.copy(updatedAt = System.currentTimeMillis())
            val list = state.value.filterNot { it.id == saved.id } + saved
            try {
                write(list)
                state.value = list
            } catch (e: Exception) {
                onError(e)
            }
        }
    }

    private fun load(): List<Entry> {
        val own = try {
            if (!file.exists()) emptyList() else {
                val arr = JSONArray(file.readText())
                (0 until arr.length()).map { Entry.fromJson(arr.getJSONObject(it)) }
            }
        } catch (e: Exception) {
            emptyList()
        }
        // A newer copy of a starter word (new translations in an app update) replaces an older saved copy.
        val seedById = seed.associateBy { it.id }
        // Starter words that were merged into another word (By → Y) are dropped from saved copies.
        val removed = setOf("bw-088", "VSana4Mf2yuHx4DOE7Fm", "VdqZQtq1CSfcQ2YeS6L7", "ZgKZTknd7EOHSoUa3fjT", "bx-337", "bx-442", "cqmaeWmr9OfCtcgmuVMx", "cxebyaju2qphks7yqtml")
        val merged = own.filterNot { it.id in removed }.map { o -> seedById[o.id]?.takeIf { it.updatedAt > o.updatedAt } ?: o }
        val ownIds = own.map { it.id }.toSet() - removed
        return merged + seed.filterNot { it.id in ownIds }
    }

    private fun write(list: List<Entry>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        val tmp = File(file.path + ".tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(file)) error("Could not write $file")
    }
}
