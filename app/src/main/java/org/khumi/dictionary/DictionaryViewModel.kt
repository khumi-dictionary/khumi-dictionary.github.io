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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.khumi.dictionary.data.DictionaryRepository
import org.khumi.dictionary.data.Entry
import org.khumi.dictionary.data.FirestoreRepository
import org.khumi.dictionary.data.LocalRepository
import org.khumi.dictionary.data.Search
import org.khumi.dictionary.data.Seed
import org.khumi.dictionary.data.Sense
import java.text.Normalizer
import java.util.UUID

sealed interface Screen {
    /** The landing page (map banner and picture cards). */
    data object Start : Screen
    /** The word list. */
    data object Home : Screen
    data object Practice : Screen
    data object Learn : Screen
    data object Settings : Screen
    data object Alphabet : Screen
    data object Voice : Screen
    data object Photo : Screen
    data class Detail(val id: String) : Screen
    data class Edit(val entry: Entry, val isNew: Boolean) : Screen
}

class DictionaryViewModel(app: Application) : AndroidViewModel(app) {

    private val seed = Seed.load(app)
    val phrases = org.khumi.dictionary.data.Phrases.load(app)
    private val repo: DictionaryRepository =
        if (FirebaseApp.getApps(app).isNotEmpty()) FirestoreRepository() else LocalRepository(app, seed)

    val isShared: Boolean get() = repo.isShared

    init {
        viewModelScope.launch(Dispatchers.IO) { org.khumi.dictionary.data.VisitCounter.log(app) }
    }

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _letter = MutableStateFlow("")
    val letter: StateFlow<String> = _letter.asStateFlow()

    private val _screen = MutableStateFlow<Screen>(Screen.Start)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** null while the first load is still running. */
    val allEntries: StateFlow<List<Entry>?> = repo.entries
        .catch { e ->
            _message.value = "Could not load the dictionary: ${e.localizedMessage ?: ""}"
            emit(emptyList())
        }
        .stateIn<List<Entry>?>(viewModelScope, SharingStarted.Eagerly, null)

    val letters: StateFlow<List<String>> = allEntries
        .map { list -> list.orEmpty().map { Search.initial(it) }.distinct().sorted() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val results: StateFlow<List<Entry>?> = combine(allEntries, _query, _letter) { list, q, l ->
        list?.let { Search.search(it, q, l) }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch { repo.ensureSeeded(seed) }
    }

    fun setQuery(text: String) { _query.value = text }
    fun setLetter(l: String) { _letter.value = l }
    fun clearMessage() { _message.value = null }

    fun open(id: String) { _screen.value = Screen.Detail(id) }
    fun home() { _screen.value = Screen.Start }
    fun words() { _screen.value = Screen.Home }
    fun practice() { _screen.value = Screen.Practice }
    fun learn() { _screen.value = Screen.Learn }

    private val _learnKind = MutableStateFlow<String?>(null)
    /** A lesson asked for on the Practice page: "mistakes", "listen" or "words". */
    val learnKind: StateFlow<String?> = _learnKind.asStateFlow()
    fun learn(kind: String) { _learnKind.value = kind; _screen.value = Screen.Learn }
    fun clearLearnKind() { _learnKind.value = null }
    fun settings() { _screen.value = Screen.Settings }
    fun alphabet() { _screen.value = Screen.Alphabet }
    fun voice() { _screen.value = Screen.Voice }
    fun photo() { _screen.value = Screen.Photo }
    fun newEntry() { _screen.value = Screen.Edit(Entry(senses = listOf(Sense())), isNew = true) }
    fun edit(entry: Entry) { _screen.value = Screen.Edit(entry, isNew = false) }

    fun back() {
        _screen.value = when (val s = _screen.value) {
            is Screen.Edit -> if (s.isNew) Screen.Home else Screen.Detail(s.entry.id)
            is Screen.Detail -> Screen.Home
            else -> Screen.Start
        }
    }

    /** Opens a related word if it is in the dictionary, otherwise searches for it. */
    fun openHeadword(name: String) {
        val key = Search.fold(name)
        val hit = allEntries.value.orEmpty().firstOrNull { Search.fold(it.headword) == key }
        if (hit != null) open(hit.id) else {
            _query.value = name
            _screen.value = Screen.Home
        }
    }

    /** True if another entry already uses this spelling (homonyms are allowed, but worth a warning). */
    fun isDuplicate(headword: String, ownId: String): Boolean {
        val key = Search.fold(headword)
        if (key.isEmpty()) return false
        return allEntries.value.orEmpty().any { it.id != ownId && Search.fold(it.headword) == key }
    }

    fun save(entry: Entry, isNew: Boolean) {
        val clean = entry.copy(
            id = entry.id.ifEmpty { UUID.randomUUID().toString().replace("-", "").take(20) },
            headword = tidy(entry.headword),
            ipa = entry.ipa.trim(),
            variants = tidy(entry.variants),
            senses = entry.senses.map { s -> Sense.KEYS.fold(s) { acc, k -> acc.with(k, tidy(acc[k])) } }.filterNot { it.isBlank },
            origin = tidy(entry.origin),
            usage = tidy(entry.usage),
            related = tidy(entry.related),
        )
        val onError: (Throwable) -> Unit = { e -> _message.value = "Could not save: ${e.localizedMessage ?: ""}" }
        viewModelScope.launch {
            try {
                repo.save(clean, isNew, onError)
                _message.value = if (isNew) "“${clean.headword}” added" else "Entry updated"
            } catch (e: Exception) {
                onError(e)
            }
        }
        _screen.value = Screen.Detail(clean.id)
    }

    private fun tidy(text: String) = Normalizer.normalize(text.trim(), Normalizer.Form.NFC)
}
