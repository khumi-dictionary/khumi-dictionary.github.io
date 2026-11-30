package org.khumi.dictionary.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Offline fallback used when Firebase is not configured: entries live in a JSON file on the phone. */
class LocalRepository(context: Context) : DictionaryRepository {
    private val file = File(context.filesDir, "entries.json")
    private val state = MutableStateFlow(load())

    override val isShared = false
    override val entries: Flow<List<Entry>> = state

    override suspend fun save(entry: Entry, onError: (Throwable) -> Unit) {
        withContext(Dispatchers.IO) {
            val saved = entry.copy(
                id = entry.id.ifEmpty { UUID.randomUUID().toString() },
                updatedAt = System.currentTimeMillis(),
            )
            val list = state.value.filterNot { it.id == saved.id } + saved
            try {
                write(list)
                state.value = list
            } catch (e: Exception) {
                onError(e)
            }
        }
    }

    private fun load(): List<Entry> = try {
        if (!file.exists()) emptyList() else {
            val array = JSONArray(file.readText())
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                Entry(
                    id = o.getString("id"),
                    khumi = o.optString("khumi"),
                    burmese = o.optString("burmese"),
                    english = o.optString("english"),
                    note = o.optString("note"),
                    updatedAt = o.optLong("updatedAt"),
                )
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun write(list: List<Entry>) {
        val array = JSONArray()
        list.forEach {
            array.put(
                JSONObject()
                    .put("id", it.id)
                    .put("khumi", it.khumi)
                    .put("burmese", it.burmese)
                    .put("english", it.english)
                    .put("note", it.note)
                    .put("updatedAt", it.updatedAt)
            )
        }
        val tmp = File(file.path + ".tmp")
        tmp.writeText(array.toString())
        if (!tmp.renameTo(file)) error("Could not write $file")
    }
}
