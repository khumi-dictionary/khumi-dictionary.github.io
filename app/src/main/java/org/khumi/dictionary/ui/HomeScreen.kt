package org.khumi.dictionary.ui

import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.khumi.dictionary.DictionaryViewModel
import org.khumi.dictionary.data.Entry

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: DictionaryViewModel) {
    val query by vm.query.collectAsStateWithLifecycle()
    val letter by vm.letter.collectAsStateWithLifecycle()
    val letters by vm.letters.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val all by vm.allEntries.collectAsStateWithLifecycle()
    var showAbout by remember { mutableStateOf(false) }
    val lockContext = LocalContext.current
    var showLock by remember { mutableStateOf(false) }
    var lockOn by remember { mutableStateOf(AppLock.isEnabled(lockContext)) }
    if (showLock) {
        val activity = lockContext as? androidx.fragment.app.FragmentActivity
        val problem = AppLock.problem(lockContext)
        AlertDialog(
            onDismissRequest = { showLock = false },
            title = { Text("Fingerprint lock") },
            text = {
                Text(
                    when {
                        problem != null && !lockOn -> problem
                        lockOn -> "The dictionary asks for your fingerprint (or phone PIN) every time it opens. Switch the lock off?"
                        else -> "Protect the dictionary: it will open only with your fingerprint, face or phone PIN."
                    },
                )
            },
            confirmButton = {
                if (problem == null || lockOn) {
                    TextButton(onClick = {
                        showLock = false
                        if (activity != null) AppLock.prompt(activity, if (lockOn) "Switch the lock off" else "Switch the lock on") {
                            lockOn = !lockOn
                            AppLock.setEnabled(lockContext, lockOn)
                        }
                    }) { Text(if (lockOn) "Switch off" else "Switch on") }
                }
            },
            dismissButton = { TextButton(onClick = { showLock = false }) { Text("Cancel") } },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Band, titleContentColor = Color.White, actionIconContentColor = Color.White,
                ),
                navigationIcon = {
                    IconButton(onClick = { vm.home() }) { Icon(Icons.Filled.Home, contentDescription = "Home", tint = Gold) }
                },
                title = {
                    Column {
                        Text("Khumi Dictionary", fontFamily = Times, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            "ခူမီး အဘိဓာန် · ${all?.size ?: 0} words",
                            style = MaterialTheme.typography.labelMedium, color = Gold,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { vm.settings() }) { Icon(Icons.Filled.Settings, contentDescription = "Settings") }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { vm.newEntry() },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add a word") },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = vm::setQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Search in any of the 22 languages") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { vm.setQuery("") }) { Icon(Icons.Filled.Clear, contentDescription = "Clear search") }
                    }
                },
                singleLine = true,
            )

            if (letters.isNotEmpty() && query.isBlank()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item { FilterChip(selected = letter.isEmpty(), onClick = { vm.setLetter("") }, label = { Text("All") }) }
                    items(letters) { l ->
                        FilterChip(selected = letter == l, onClick = { vm.setLetter(l) }, label = { Text(l) })
                    }
                }
            }

            val list = results
            val allForWbw by vm.allEntries.collectAsStateWithLifecycle()
            WordByWordCard(query, allForWbw.orEmpty(), vm)
            when {
                list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                list.isEmpty() -> Box(
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (query.isBlank()) "No words yet. Tap “Add a word” to add the first one."
                        else "No word matches “$query”. You can add it with “Add a word”.",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(list, key = { it.id }) { entry ->
                        WordRow(entry) { vm.open(entry.id) }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("Khumi Dictionary · ခူမီး အဘိဓာန်") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("An open Khumi dictionary with meanings in Burmese, English, German, Thai, Japanese, Korean, Chinese, Malay, Hindi, Bengali, Mizo and Lai. Anyone can search it, add new words and correct existing ones.")
                    Text(
                        if (vm.isShared) "Shared dictionary: words you add are visible to everyone."
                        else "Offline mode: words you add are saved only on this phone.",
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text("Edited and published by Khumi Newsbox", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun WordRow(entry: Entry, onClick: () -> Unit) {
    val first = entry.senses.firstOrNull()
    val gloss = listOfNotNull(first?.en?.takeIf { it.isNotBlank() }, first?.my?.takeIf { it.isNotBlank() }).joinToString(" · ")
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    entry.headword,
                    fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 19.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (!first?.pos.isNullOrBlank()) {
                    Text(
                        "  ${first?.pos}",
                        fontStyle = FontStyle.Italic,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        supportingContent = {
            if (gloss.isNotEmpty()) Text(gloss, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
    )
}

/** Several Khumi words typed in search: each word's meaning and a rough combined translation. */
@Composable
private fun WordByWordCard(query: String, entries: List<org.khumi.dictionary.data.Entry>, vm: DictionaryViewModel) {
    val fold = { t: String -> java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().replace(Regex("[.,!?;:\"“”]"), " ").replace(Regex("\\s+"), " ").trim() }
    val toks = fold(query).split(" ").filter { it.isNotEmpty() }
    if (toks.size < 2 || toks.size > 30) return
    val byKey = remember(entries) { entries.groupBy { fold(it.headword).replace("?", "").trim() }.mapValues { it.value.first() } }
    fun lookup(w: String) = byKey[w] ?: if (w.endsWith("chi")) byKey[w.dropLast(3)] else null
    val parts = mutableListOf<Pair<String, org.khumi.dictionary.data.Entry?>>()
    var i = 0
    while (i < toks.size) {
        var n = 0; var hit: org.khumi.dictionary.data.Entry? = null
        for (k in listOf(3, 2, 1)) if (i + k <= toks.size) { val e = lookup(toks.subList(i, i + k).joinToString(" ")); if (e != null) { hit = e; n = k; break } }
        parts += (if (hit != null) toks.subList(i, i + n).joinToString(" ") else toks[i]) to hit
        i += if (n > 0) n else 1
    }
    if (parts.none { it.second != null }) return
    fun first(e: org.khumi.dictionary.data.Entry) = e.senses.firstOrNull { it.en.isNotBlank() } ?: e.senses.first()
    fun gram(e: org.khumi.dictionary.data.Entry): Boolean { val s = first(e); return Regex("particle|auxiliary|classifier").containsMatchIn(s.pos) || Regex("marker|nominali[sz]er|completed action|causative|quotative|imperative|jussive|vocative|copula|statement-final", RegexOption.IGNORE_CASE).containsMatchIn(s.en) }
    val short = { t: String -> t.split(';', '(').first().split(',').first().removePrefix("to ").replace("?", "").trim() }
    val myOf = { e: org.khumi.dictionary.data.Entry -> (e.senses.firstOrNull { it.my.isNotBlank() }?.my ?: "").split('၊', ',', '(').first().replace("?", "").replace("။", "").trim() }
    val kept = parts.filter { it.second == null || !gram(it.second!!) }
    val lc = { w: String, e: org.khumi.dictionary.data.Entry -> if ("proper" in first(e).pos || w == "I" || w == "God") w else w.replaceFirstChar { it.lowercase() } }
    val enW = kept.map { (_, e) -> e?.let { lc(short(first(it).en), it) }?.ifBlank { "?" } ?: "?" }.toMutableList()
    val myW = kept.map { (_, e) -> e?.let { myOf(it).removeSuffix("လဲ့").removeSuffix("လဲ").removeSuffix("လား").trim() }?.ifBlank { "?" } ?: "?" }.toMutableList()
    // "Whose": a person word before a thing becomes my / your / his … (Nang i ahawi = your friend · သင့်သူငယ်ချင်း).
    val poss = mapOf("i" to "my", "you" to "your", "he" to "his", "she" to "her", "we" to "our", "they" to "their", "it" to "its")
    val possMy = mapOf("ငါ" to "ငါ့", "သင်" to "သင့်", "သူ" to "သူ့", "ကျွန်တော်" to "ကျွန်တော့်")
    val isNoun = { e: org.khumi.dictionary.data.Entry? -> e != null && e.senses.any { "noun" in it.pos } && e.senses.none { "verb" in it.pos } }
    val joinNext = mutableSetOf<Int>()
    for (k in 0 until kept.size - 1) {
        val pw = poss[enW[k].lowercase()]
        if (kept[k].second != null && pw != null && isNoun(kept[k + 1].second)) { enW[k] = pw; myW[k] = possMy[myW[k]] ?: myW[k]; joinNext += k }
    }
    var en = enW.joinToString(" ")
    var my = myW.indices.filter { it - 1 !in joinNext }.joinToString(" ") { k -> if (k in joinNext) myW[k] + myW[k + 1] else myW[k] }
    // Questions: the Burmese ending comes from the dictionary's own question words (Mo, A).
    val qWord = parts.mapNotNull { it.second }.firstOrNull { Regex("question marker", RegexOption.IGNORE_CASE).containsMatchIn(first(it).en) }
    val isQ = query.trim().endsWith("?") || qWord != null || parts.any { it.second?.let { e -> first(e).en.trim().endsWith("?") } == true }
    if (isQ) {
        val wh = parts.any { it.second?.let { e -> Regex("^(what|who|where|when|how|why|which)\\b", RegexOption.IGNORE_CASE).containsMatchIn(short(first(e).en)) } == true }
        en = en.trimEnd('?')
        if (!wh) Regex("^(i|you|we|they|he|she|it)\\b", RegexOption.IGNORE_CASE).find(en)?.let { m -> if (en.contains(' ')) en = (if (m.value.lowercase() in listOf("he", "she", "it")) "does " else "do ") + en }
        en += "?"
        my = my.removeSuffix("သည်").replace(Regex("^(သင်|မင်း|ငါ|ကျွန်တော်|သူ|ငါတို့|သူတို့)\\s+ရှိ"), "$1မှာ ရှိ")
        my += qWord?.let { myOf(it) }?.ifBlank { null } ?: (if (wh) byKey["mo"]?.let { myOf(it) } ?: "လဲ" else byKey["a"]?.let { myOf(it) } ?: "လား")
    }
    androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Word by word · စကားလုံး တစ်လုံးချင်း", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            parts.forEach { (w, e) ->
                Row(Modifier.fillMaxWidth().let { m -> if (e != null) m.clickable { vm.open(e.id) } else m }) {
                    Text(w, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.width(110.dp))
                    Text(e?.senses?.filter { it.en.isNotBlank() || it.my.isNotBlank() }?.joinToString(" | ") { listOf(it.en, it.my).filter { x -> x.isNotBlank() }.joinToString(" · ") } ?: "not in the dictionary yet",
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            HorizontalDivider()
            Text("Possible meaning: “$en”", fontWeight = FontWeight.Bold)
            Text("“$my”")
            Text("Put together from the meaning of each word (grammar words left out), so the real translation can differ.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
