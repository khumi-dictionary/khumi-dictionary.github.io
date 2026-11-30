package org.khumi.dictionary

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.khumi.dictionary.data.DictionaryRepository
import org.khumi.dictionary.data.Entry
import org.khumi.dictionary.data.FirestoreRepository
import org.khumi.dictionary.data.LocalRepository
import org.khumi.dictionary.data.Search
import java.text.Normalizer

class DictionaryViewModel(app: Application) : AndroidViewModel(app) {

    private val repo: DictionaryRepository =
        if (FirebaseApp.getApps(app).isNotEmpty()) FirestoreRepository() else LocalRepository(app)

    val isShared: Boolean get() = repo.isShared

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** null while the first load is still running. */
    val allEntries: StateFlow<List<Entry>?> = repo.entries
        .catch { e ->
            _message.value = app.getString(R.string.load_failed, e.localizedMessage ?: "")
            emit(emptyList())
        }
        .stateIn<List<Entry>?>(viewModelScope, SharingStarted.Eagerly, null)

    val results: StateFlow<List<Entry>?> = combine(allEntries, _query) { list, q ->
        list?.let { Search.search(it, q) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setQuery(text: String) {
        _query.value = text
    }

    fun clearMessage() {
        _message.value = null
    }

    /** True if another entry already uses this Khumi spelling (homonyms are allowed, but worth a warning). */
    fun isDuplicate(khumi: String, ownId: String): Boolean {
        val key = Search.fold(khumi)
        if (key.isEmpty()) return false
        return allEntries.value.orEmpty().any { it.id != ownId && Search.fold(it.khumi) == key }
    }

    fun save(entry: Entry) {
        val clean = entry.copy(
            khumi = tidy(entry.khumi),
            burmese = tidy(entry.burmese),
            english = tidy(entry.english),
            note = tidy(entry.note),
        )
        val onError: (Throwable) -> Unit = { e ->
            _message.value = getApplication<Application>().getString(R.string.save_failed, e.localizedMessage ?: "")
        }
        viewModelScope.launch {
            try {
                repo.save(clean, onError)
            } catch (e: Exception) {
                onError(e)
            }
        }
    }

    private fun tidy(text: String) = Normalizer.normalize(text.trim(), Normalizer.Form.NFC)
}
