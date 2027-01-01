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
            ToKhumiCard(query, allForWbw.orEmpty(), vm)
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
                    Text("Edited and published by J.W", style = MaterialTheme.typography.bodySmall)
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
    val byKey = remember(entries) {
        val m = entries.groupBy { fold(it.headword).replace("?", "").trim() }.mapValues { it.value.first() }.toMutableMap()
        // Other spellings (variants) find the word too.
        entries.forEach { e -> e.variants.split(',', ';').map { fold(it).replace("?", "").trim() }.filter { it.isNotEmpty() }.forEach { m.putIfAbsent(it, e) } }
        m
    }
    fun lookup(w: String) = byKey[w] ?: if (w.endsWith("chi")) byKey[w.dropLast(3)] else null
    // Longest dictionary match first: whole phrases in the dictionary (e.g. "150th rie neing aly nai pawi") win over single words.
    val maxW = (byKey.keys.maxOfOrNull { it.split(' ').size } ?: 1).coerceIn(1, 30)
    val parts = mutableListOf<Pair<String, org.khumi.dictionary.data.Entry?>>()
    var i = 0
    while (i < toks.size) {
        var n = 0; var hit: org.khumi.dictionary.data.Entry? = null
        for (k in minOf(maxW, toks.size - i) downTo 1) { val e = lookup(toks.subList(i, i + k).joinToString(" ")); if (e != null && !(k > 1 && toks[i + k - 1] == "y" && lookup(toks.subList(i, i + k - 1).joinToString(" ")) != null)) { hit = e; n = k; break } }
        parts += (if (hit != null) toks.subList(i, i + n).joinToString(" ") else toks[i]) to hit
        i += if (n > 0) n else 1
    }
    if (parts.none { it.second != null }) return
    // Mostly not Khumi words (English "I want to eat"): ToKhumiCard shows the Khumi instead.
    if (parts.filter { it.second != null }.sumOf { it.first.split(" ").size } * 2 <= toks.size) return
    fun first(e: org.khumi.dictionary.data.Entry) = e.senses.firstOrNull { it.en.isNotBlank() } ?: e.senses.first()
    fun gram(e: org.khumi.dictionary.data.Entry): Boolean { val s = first(e); return Regex("particle|auxiliary|classifier").containsMatchIn(s.pos) || Regex("marker|nominali[sz]er|completed action|causative|quotative|imperative|jussive|vocative|copula|statement-final", RegexOption.IGNORE_CASE).containsMatchIn(s.en) }
    // A meaning that starts with brackets, e.g. "(၁၅၀)ခုနှစ်ပြည့် ပွဲတော်", keeps the bracketed part instead of becoming empty.
    val unwrap = { t: String -> t.replace(Regex("^\\s*\\(([^)]*)\\)\\s*"), "$1") }
    val short = { t: String -> unwrap(t).split(';', '(').first().split(',').first().removePrefix("to ").replace("?", "").trim() }
    val myOf = { e: org.khumi.dictionary.data.Entry -> (e.senses.firstOrNull { it.my.isNotBlank() }?.my ?: "").let(unwrap).split('၊', ',', '(').first().replace("?", "").replace("။", "").trim() }
    // "i" before bo / ai / ngai is the verb "sleep" (otherwise "of"): its verb meaning is put first.
    val after = setOf("bo", "ai", "ngai", "a", "mo", "he", "be", "ba", "jo", "y")
    for (k in parts.indices) {
        val (w, e) = parts[k]
        if (w == "i" && e != null && k + 1 < parts.size && parts[k + 1].first in after) {
            val vs = e.senses.firstOrNull { "verb" in it.pos }
            if (vs != null) parts[k] = w to e.copy(senses = listOf(vs) + (e.senses - vs))
        }
    }
    // "hawi" is "good" at the end or before y / kham / bo … (Noso hawi y = the health is not good); "with, and" only between words.
    val goodNext = setOf("y", "kham", "bo", "he", "ne", "prai", "han", "a", "mo", "keh", "ba")
    for (k in parts.indices) {
        val (w, e) = parts[k]
        if (w == "hawi" && e != null && (k + 1 >= parts.size || parts[k + 1].first in goodNext)) {
            val gs = e.senses.firstOrNull { it.en.trim().startsWith("good", true) } ?: e.senses.firstOrNull { Regex("\\bgood\\b", RegexOption.IGNORE_CASE).containsMatchIn(it.en) }
            if (gs != null) parts[k] = w to e.copy(senses = listOf(gs.copy(pos = "adjective", en = "good", my = "ကောင်း")) + (e.senses - gs))
        }
    }
    // "bang" after a verb and before bo means "already finished", not "tired" (Chaa bang bo = have finished eating; Kai bang bo = I am tired).
    val verbS = { e: org.khumi.dictionary.data.Entry? -> e?.senses?.firstOrNull { "verb" in it.pos && "adverb" !in it.pos } }
    val finAt = (1 until parts.size).firstOrNull { k -> parts[k].first in setOf("bang", "chum") && verbS(parts[k - 1].second) != null &&
        Regex("^(veng )?bo( a)?$").matches(parts.drop(k + 1).joinToString(" ") { it.first }) }
    val kept = parts.filter { (w, e) -> e == null || w == "i" && "verb" in first(e).pos || !gram(e) }
    val lc = { w: String, e: org.khumi.dictionary.data.Entry -> if ("proper" in first(e).pos || w == "I" || w == "God") w else w.replaceFirstChar { it.lowercase() } }
    val enW = kept.map { (w, e) -> e?.let { lc(short(first(it).en), it) }?.ifBlank { w } ?: w }.toMutableList()
    val myW = kept.map { (w, e) -> e?.let { unwrap(first(it).my.ifBlank { myOf(it) }).split('၊', ',', '(').first().replace("?", "").replace("။", "").removeSuffix("လဲ့").removeSuffix("လဲ").removeSuffix("လား").trim() }?.ifBlank { w } ?: w }.toMutableList()
    // "Whose": a person word before a thing becomes my / your / his … (Nang i ahawi = your friend · သင့်သူငယ်ချင်း).
    val poss = mapOf("i" to "my", "you" to "your", "he" to "his", "she" to "her", "we" to "our", "they" to "their", "it" to "its")
    val possMy = mapOf("ငါ" to "ငါ့", "သင်" to "သင့်", "သူ" to "သူ့", "ကျွန်တော်" to "ကျွန်တော့်")
    val isNoun = { e: org.khumi.dictionary.data.Entry? -> e != null && e.senses.any { "noun" in it.pos } && e.senses.none { "verb" in it.pos } }
    // "kham" after a word means very / a lot.
    for (k in 1 until kept.size) if (kept[k].first == "kham" && kept[k - 1].second != null) {
        val pe = kept[k - 1].second!!; val isV = "verb" in first(pe).pos || first(pe).en.startsWith("to ")
        enW[k - 1] = if (isV) enW[k - 1] + " a lot" else "very " + enW[k - 1]; myW[k - 1] = "အရမ်း" + myW[k - 1]; enW[k] = ""; myW[k] = ""
    }
    // phi after a describing word = too (ji phi = too heavy), after a verb = too much.
    for (k in 1 until kept.size) if (kept[k].first == "phi" && kept[k].second != null && kept[k - 1].second != null) {
        val pe = kept[k - 1].second!!; val isV = ("verb" in first(pe).pos && "adverb" !in first(pe).pos) || first(pe).en.startsWith("to ")
        enW[k - 1] = if (isV) enW[k - 1] + " too much" else "too " + enW[k - 1]; myW[k - 1] = myW[k - 1].removeSuffix("သော").removeSuffix("သည်") + "လွန်း"; enW[k] = ""; myW[k] = ""
    }
    // "Saneing" (years) before a number phrase that already says the years (Saneing 150th rie neing aly nai pawi): not said twice.
    for (k in 0 until kept.size - 1) if (kept[k].second != null && kept[k].first == "saneing" && kept[k + 1].second != null && kept[k + 1].first.firstOrNull()?.isDigit() == true && Regex("နှစ်|anniversar|year", RegexOption.IGNORE_CASE).containsMatchIn(myW[k + 1] + " " + enW[k + 1])) { enW[k] = ""; myW[k] = "" }
    val joinNext = mutableSetOf<Int>()
    val enWOrig = enW.toList(); val myWOrig = myW.toList()
    for (k in 0 until kept.size - 1) {
        val pw = poss[enW[k].lowercase()]
        if (kept[k].second != null && pw != null && isNoun(kept[k + 1].second)) { enW[k] = pw; myW[k] = possMy[myW[k]] ?: myW[k]; joinNext += k }
    }
    var en = enW.filter { it.isNotBlank() }.joinToString(" ")
    var my = myW.indices.filter { it - 1 !in joinNext && myW[it].isNotBlank() }.joinToString(" ") { k -> if (k in joinNext) myW[k] + myW[k + 1] else myW[k] }
    // Questions: the Burmese ending comes from the dictionary's own question words (Mo, A).
    val qWord = parts.mapNotNull { it.second }.firstOrNull { Regex("question marker", RegexOption.IGNORE_CASE).containsMatchIn(first(it).en) }
    val isQ = query.trim().endsWith("?") || qWord != null || parts.any { it.second?.let { e -> first(e).en.trim().endsWith("?") } == true }
    // Statements: build a sentence. Khumi and Burmese put the verb last; English puts it after the subject.
    if (!isQ) {
        data class U(var en: String, var my: String, val e: org.khumi.dictionary.data.Entry?, val poss: Boolean = false, val k: Int = -1)
        val us = mutableListOf<U>()
        for (k in kept.indices) {
            if (k - 1 in joinNext || kept[k].first == "ngai" || (kept[k].first == "kaw" && k > 0) || enW[k].isBlank()) continue
            us += if (k in joinNext) U(enW[k] + " " + enW[k + 1], myW[k] + myW[k + 1], kept[k + 1].second, true, k) else U(enW[k], myW[k], kept[k].second)
        }
        val isVerb = { e: org.khumi.dictionary.data.Entry? -> e != null && ("verb" in first(e).pos || first(e).en.startsWith("to ")) }
        var v = us.indexOfFirst { isVerb(it.e) }
        if (v < 0) for (k in us.indices.reversed()) {
            if (k == 0) break
            val vs = us[k].e?.senses?.firstOrNull { "verb" in it.pos || it.en.startsWith("to ") } ?: continue
            us[k].en = short(vs.en); if (vs.my.isNotBlank()) us[k].my = vs.my.split('၊', ',', '(').first().trim(); v = k; break
        }
        val hasW = { w: String -> parts.any { it.first == w } }
        // No verb: "X good" is "X is good".
        if (v < 0 && us.size >= 2 && us.last().e?.let { "adj" in first(it).pos } == true) {
            val last = us.last(); val subj0 = us.dropLast(1)
            val sE = subj0.joinToString(" ") { u -> if (!u.poss && u.e != null && "noun" in first(u.e).pos && !Regex("proper|name").containsMatchIn(first(u.e).pos) && !Regex("^(i|you|he|she|it|we|they)$", RegexOption.IGNORE_CASE).matches(u.en)) "the " + u.en else u.en }
            val be = when { sE.equals("i", true) -> "am"; Regex("^(you|we|they)$", RegexOption.IGNORE_CASE).matches(sE) -> "are"; else -> "is" }
            val neg0 = hasW("y")
            en = ("$sE $be" + (if (neg0) " not " else " ") + last.en).replaceFirstChar { it.uppercase() } + "."
            val st = last.my.removeSuffix("သည်").removeSuffix("သော")
            my = subj0.joinToString(" ") { it.my } + " " + (if (neg0) (if (st.startsWith("အရမ်း")) "အရမ်းမ" + st.removePrefix("အရမ်း") else "မ$st") + "ဘူး" else st + (if (hasW("bo")) "ပြီ" else "တယ်")) + "။"
        }
        // Person + thing + doing word without "i" (of): the person is the doer (Kai cha tajiu = I write letters).
        val intr = Regex("^(sleep|go|come|run|stand|sit|die|laugh|cry|live|walk|hurt|fall|grow|weep|rest|wait|arrive|return|flee)$", RegexOption.IGNORE_CASE)
        if (v > 0 && us[0].poss && kept.none { it.first == "i" && it.second?.let { e -> "verb" !in first(e).pos } == true } && !intr.matches(us[v].en.substringBefore(' '))) {
            val k0 = us[0].k
            us.removeAt(0); us.add(0, U(enW[k0 + 1].let { it }, myW[k0 + 1], kept[k0 + 1].second)); us.add(0, U(enWOrig[k0], myWOrig[k0], kept[k0].second)); v += 1
        }
        if (v > 0) {
            val has = { w: String -> parts.any { it.first == w } }
            val irr = mapOf("hurt" to "hurt", "cut" to "cut", "sleep" to "slept", "eat" to "eaten", "go" to "gone", "see" to "seen", "come" to "come", "do" to "done", "make" to "made", "give" to "given", "get" to "got", "know" to "known", "say" to "said", "tell" to "told", "take" to "taken", "write" to "written", "run" to "run", "buy" to "bought", "drink" to "drunk", "read" to "read", "find" to "found", "think" to "thought", "speak" to "spoken", "sit" to "sat", "stand" to "stood", "have" to "had", "be" to "been", "begin" to "begun", "forget" to "forgotten", "hear" to "heard", "meet" to "met", "leave" to "left", "sell" to "sold", "teach" to "taught", "fall" to "fallen", "grow" to "grown", "bring" to "brought", "lose" to "lost", "pay" to "paid", "send" to "sent", "wear" to "worn", "hide" to "hidden", "feel" to "felt", "keep" to "kept")
            fun pp(b: String) = irr[b] ?: if (b.endsWith("e")) b + "d" else if (Regex("[^aeiou]y$").containsMatchIn(b)) b.dropLast(1) + "ied" else b + "ed"
            fun s3(b: String) = when { b == "have" -> "has"; b == "be" -> "is"; Regex("(s|sh|ch|x|o)$").containsMatchIn(b) -> b + "es"; Regex("[^aeiou]y$").containsMatchIn(b) -> b.dropLast(1) + "ies"; else -> b + "s" }
            val pron = Regex("^(i|you|he|she|it|we|they|we all|you all|who|what|this|that)$", RegexOption.IGNORE_CASE)
            for (k in us.indices) { val u = us[k]; val e = u.e
                if (k != v && !u.poss && e != null && "noun" in first(e).pos && !Regex("proper|name").containsMatchIn(first(e).pos) && !pron.matches(u.en)) u.en = "the " + u.en }
            val sEn = us[0].en
            val third = !Regex("^(i|you|we|they|we all|you all)$", RegexOption.IGNORE_CASE).matches(sEn)
            val base = us[v].en; val head = base.substringBefore(' '); val tail = base.substring(head.length)
            // "y" right after the verb (or after ngai) means "not".
            val vi = parts.indexOfFirst { it.second != null && it.second?.id == us[v].e?.id }
            val neg = vi >= 0 && ((vi + 1 < parts.size && parts[vi + 1].first == "y") || (vi + 2 < parts.size && parts[vi + 1].first in setOf("ngai", "kaw") && parts[vi + 2].first == "y"))
            val can = has("kaw") && vi >= 0 && parts[vi].first != "kaw"
            val vp = if (can) (if (neg) "cannot " else if (has("ai") && !has("bo")) "will be able to " else "can ") + base else if (neg) when {
                has("ngai") -> (if (third) "does" else "do") + " not want to " + base
                has("ai") && !has("bo") -> "will not $base"
                has("bo") -> (if (third) "has" else "have") + " not " + pp(head) + tail
                else -> (if (third) "does" else "do") + " not " + base
            } else when { has("ngai") -> (if (third) "wants" else "want") + " to " + base; has("ai") && !has("bo") -> "will $base"; has("bo") -> (if (third) "has " else "have ") + pp(head) + tail; third -> s3(head) + tail; else -> base }
            val objs = us.subList(1, v).map { it.en }
            val andList = if (objs.size < 2) objs.joinToString("") else objs.dropLast(1).joinToString(", ") + " and " + objs.last()
            val sent = listOf(sEn, vp, andList).plus(us.drop(v + 1).map { it.en }).filter { it.isNotBlank() }.joinToString(" ")
            en = sent.replaceFirstChar { it.uppercase() } + "."
            val pronMy = setOf("ငါ", "ကျွန်တော်", "သင်", "မင်း", "သူ", "ကျွန်ုပ်တို့", "ငါတို့", "သူတို့", "သင်တို့")
            val stem = us[v].my.removeSuffix("သည်").removeSuffix("သော")
            var negStem = "မ$stem"
            val vw = if (vi >= 0) parts[vi].first else ""
            if (' ' in vw) {
                val lm = byKey[vw.substringAfterLast(' ')]?.senses?.firstOrNull { "verb" in it.pos && it.my.isNotBlank() }?.my?.split('၊', ',', '(')?.first()?.trim()?.removeSuffix("သည်")
                if (!lm.isNullOrBlank() && stem.endsWith(lm) && stem.length > lm.length) negStem = stem.dropLast(lm.length) + "မ" + lm
            }
            val vMy = if (can) (if (neg) negStem + "တတ်ဘူး" else stem + "တတ်" + (if (has("bo")) "ပြီ" else if (has("ai")) "မယ်" else "တယ်")) else if (neg) negStem + (if (has("ngai")) "ချင်" else "") + (if (has("bo")) "သေးဘူး" else "ဘူး")
                else stem + (if (has("ngai")) "ချင်" else "") + (if (has("bo")) "ပြီ" else if (has("ai")) "မယ်" else "တယ်")
            val si = parts.indexOfFirst { it.second != null && it.second?.id == us[0].e?.id }
            val lyAfter = si >= 0 && si + 1 < parts.size && parts[si + 1].first == "ly"
            val subjMy = us[0].my + if (us[v].my.startsWith("ရှိ") && us[0].my in pronMy) "မှာ" else if (lyAfter) "က" else ""
            my = (listOf(subjMy) + us.subList(1, v).map { it.my } + vMy + us.drop(v + 1).map { it.my }).joinToString(" ") + "။"
        }
    }
    if (isQ) {
        val wh = parts.any { it.second?.let { e -> Regex("^(what|who|where|when|how|why|which)\\b", RegexOption.IGNORE_CASE).containsMatchIn(short(first(e).en)) } == true }
        en = en.trimEnd('?')
        if (!wh) Regex("^(i|you|we|they|he|she|it)\\b", RegexOption.IGNORE_CASE).find(en)?.let { m -> if (en.contains(' ')) en = (if (m.value.lowercase() in listOf("he", "she", "it")) "does " else "do ") + en }
        en += "?"
        my = my.removeSuffix("သည်").replace(Regex("^(သင်|မင်း|ငါ|ကျွန်တော်|သူ|ငါတို့|သူတို့)\\s+ရှိ"), "$1မှာ ရှိ")
        my += qWord?.let { myOf(it) }?.ifBlank { null } ?: (if (wh) byKey["mo"]?.let { myOf(it) } ?: "လဲ" else byKey["a"]?.let { myOf(it) } ?: "လား")
    }
    // Questions with kaw (can): "do you listen can?" → "can you listen?"
    if (en.endsWith("?") && parts.any { it.first == "kaw" }) {
        en = "can " + en.removePrefix("do ").removePrefix("does ").removeSuffix(" can?") .removeSuffix("?") + "?"
        my = my.replaceFirst(Regex("(သည်)? တတ်"), "တတ်")
    }
    // Verb + bang / chum (+ veng) + bo (+ a?) = have (completely) finished doing it · (verb)ပြီးပြီ.
    if (finAt != null) {
        val vs = verbS(parts[finAt - 1].second)!!
        val before = parts.take(finAt - 1); val ly = before.any { it.first == "ly" }; val bef = before.filter { it.first != "ly" }
        val isP = { e: org.khumi.dictionary.data.Entry? -> e != null && poss.containsKey(short(first(e).en).lowercase()) }
        if (bef.all { it.second != null && (isP(it.second) || "noun" in first(it.second!!).pos) }) {
            val tail = parts.drop(finAt + 1).map { it.first }
            val all = "veng" in tail; val q = "a" in tail || query.trim().endsWith("?")
            val sp = bef.firstOrNull()?.takeIf { isP(it.second) || ly }; val obj = if (sp != null) bef.drop(1) else bef
            val enP = { e: org.khumi.dictionary.data.Entry -> lc(short(first(e).en), e) }
            val s1 = sp?.let { enP(it.second!!) }?.let { if (it.equals("i", true)) "I" else it } ?: ""
            val hv = if (Regex("^(he|she|it)$", RegexOption.IGNORE_CASE).matches(s1) || (sp != null && !isP(sp.second))) "has" else "have"
            val base = short(vs.en); val x = base.substringBefore(' ')
            val g = when {
                x.endsWith("ie") -> x.dropLast(2) + "ying"
                x != "be" && Regex("([^aeiou]e|ue)$").containsMatchIn(x) -> x.dropLast(1) + "ing"
                x in setOf("run", "sit", "cut", "get", "put", "stop", "hit", "swim", "dig", "let", "win", "shut", "rub", "chop", "wrap") -> x + x.last() + "ing"
                else -> x + "ing"
            } + base.substring(x.length)
            val core = (if (all) "completely " else "") + "finished " + g + (if (obj.isEmpty()) "" else " " + obj.joinToString(" ") { enP(it.second!!) })
            en = (if (q) "$hv ${s1.ifEmpty { "you" }} $core?" else (if (s1.isEmpty()) "" else "$s1 ") + "$hv $core.").replaceFirstChar { it.uppercase() }
            val stemMy = unwrap(vs.my).split('၊', ',', '(').first().replace("။", "").trim().removeSuffix("သည်").removeSuffix("သော")
            my = (listOf(sp?.let { myOf(it.second!!) + (if (ly) "က" else "") } ?: "") + obj.map { myOf(it.second!!) } + (if (all) "လုံးဝ" else "") + (stemMy + "ပြီးပြီ" + (if (q) "လား" else ""))).filter { it.isNotBlank() }.joinToString(" ") + "။"
        }
    }
    // … V ai a, V y ai a = whether … will V or not · Vမလား၊ မVဘူးလား.
    val np = parts.size
    if (np >= 7 && parts.takeLast(3).joinToString(" ") { it.first } == "y ai a" && parts[np - 6].first == "ai" && parts[np - 5].first == "a" && (parts[np - 7].first == parts[np - 4].first || parts[np - 7].first.endsWith(" " + parts[np - 4].first)) && parts[np - 4].second != null) {
        val ve = parts[np - 7].second
        val vs = verbS(ve) ?: ve?.senses?.firstOrNull { "adjective" in it.pos }
        val before = parts.take(np - 7); val ly = before.any { it.first == "ly" }; val bef = before.filter { it.first != "ly" }
        val isP = { e: org.khumi.dictionary.data.Entry? -> e != null && poss.containsKey(short(first(e).en).lowercase()) }
        if (vs != null && bef.all { it.second != null && (isP(it.second) || "noun" in first(it.second!!).pos) }) {
            val sp = bef.firstOrNull()?.takeIf { isP(it.second) || ly }; val obj = if (sp != null) bef.drop(1) else bef
            val enP = { e: org.khumi.dictionary.data.Entry -> lc(short(first(e).en), e) }
            val s1 = sp?.let { enP(it.second!!) }?.let { if (it.equals("i", true)) "I" else it } ?: ""
            en = "Whether " + (if (s1.isEmpty()) "to " else "$s1 will ") + (if ("verb" in vs.pos) "" else "be ") + short(vs.en) + (if (obj.isEmpty()) "" else " " + obj.joinToString(" ") { enP(it.second!!) }) + " or not."
            val cut = { m: String -> unwrap(m).split('၊', ',', '(').first().replace("။", "").trim().removeSuffix("သည်").removeSuffix("သော") }
            val st = cut(vs.my); val st2 = if (parts[np - 7].first == parts[np - 4].first) st else cut(first(parts[np - 4].second!!).my)
            my = (listOf(sp?.let { myOf(it.second!!) } ?: "") + obj.map { myOf(it.second!!) } + (st + "မလား၊ မ" + st2 + "ဘူးလား")).filter { it.isNotBlank() }.joinToString(" ") + "။"
        }
    }
    androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Word by word · စကားလုံး တစ်လုံးချင်း", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            parts.filter { it.second != null }.forEach { (w, e) ->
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

/** English, Burmese or another language typed in search: a phrase-book sentence and the Khumi word by word (verb last). */
@Composable
private fun ToKhumiCard(query: String, entries: List<org.khumi.dictionary.data.Entry>, vm: DictionaryViewModel) {
    val fold = { t: String -> java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase() }
    val tok = { t: String -> fold(t).replace(Regex("[.,!?;:\"“”'’()/]"), " ").split(Regex("\\s+")).filter { it.isNotEmpty() } }
    val my = Regex("[\\u1000-\\u109f]").containsMatchIn(query)
    val stop = setOf("a", "an", "the", "is", "am", "are", "was", "were", "be", "it", "do", "does", "did", "to", "of", "please", "very", "so", "just", "some")
    val qt = if (my) emptyList() else tok(query)
    if (!my && qt.size < 2) return
    val keyed = remember(entries) { entries.associateBy { fold(it.headword).replace("?", "").trim() } }
    // Mostly Khumi words: WordByWordCard handles it.
    if (!my && qt.count { keyed.containsKey(it) } * 2 > qt.size) return
    val content = qt.filter { it !in stop }
    // 1) Phrase book: the sentence that shares the most words, in any of its languages.
    val phrase = vm.phrases.mapNotNull { ph ->
        val texts = listOf(ph.en, ph.my) + ph.more.map { it.second }
        if (my) {
            val qs = query.replace(Regex("[\\s။၊?.,!]"), "")
            val b = ph.my.replace(Regex("[\\s။၊?.,!]"), "")
            if (b.isNotEmpty() && (b.contains(qs) || qs.contains(b))) ph to (100 - kotlin.math.abs(b.length - qs.length)).toDouble() else null
        } else {
            val set = texts.flatMap { tok(it) }.toSet()
            val hit = content.count { it in set }
            if (hit >= 2) ph to hit.toDouble() / content.size else null
        }
    }.maxByOrNull { it.second }?.first
    // 2) Each word: the Khumi word whose meaning is exactly that word (then words inside longer meanings).
    val index = remember(entries) {
        val m = LinkedHashMap<String, org.khumi.dictionary.data.Entry>()
        val keysOf = { v: String -> v }
        entries.forEach { e -> e.senses.forEach { x -> (listOf(x.en, x.my) + org.khumi.dictionary.data.OTHER_LANGS.map { x[it.key] }).filter { it.isNotBlank() }.forEach { v ->
            val whole = if (Regex("[\\u1000-\\u109f]").containsMatchIn(v)) v.trim() else tok(v).filter { it !in stop }.joinToString(" ").removePrefix("to ")
            if (whole.isNotEmpty()) m.putIfAbsent(keysOf(whole), e) } } }
        entries.forEach { e -> e.senses.forEach { x -> (listOf(x.en, x.my) + org.khumi.dictionary.data.OTHER_LANGS.map { x[it.key] }).filter { it.isNotBlank() }.forEach { v ->
            v.split(',', ';', '/', '၊').forEach { part -> val k = if (Regex("[\\u1000-\\u109f]").containsMatchIn(part)) part.trim() else tok(part).filter { it !in stop }.joinToString(" ").removePrefix("to ")
                if (k.isNotEmpty()) m.putIfAbsent(k, e) } } } }
        m
    }
    val pick = mutableListOf<Pair<String, org.khumi.dictionary.data.Entry?>>()
    if (my) {
        val keys = index.keys.filter { Regex("[\\u1000-\\u109f]").containsMatchIn(it) }.map { it.removeSuffix("သည်").removeSuffix("သော") }.filter { it.length > 1 }.sortedByDescending { it.length }
        val qs = query.replace(Regex("[\\s။၊?.,!]"), "")
        var i = 0
        while (i < qs.length) { val k = keys.firstOrNull { qs.startsWith(it, i) }; if (k != null) { pick += k to (index[k] ?: index[k + "သည်"] ?: index[k + "သော"]); i += k.length } else i++ }
    } else {
        val stems = { w: String -> listOf(w, w.removeSuffix("s"), w.removeSuffix("es"), w.replace(Regex("ies$"), "y"), w.removeSuffix("ing"), w.replace(Regex("ing$"), "e"), w.removeSuffix("ed"), w.replace(Regex("ed$"), "e")) }
        var i = 0
        while (i < qt.size) {
            var hit: org.khumi.dictionary.data.Entry? = null; var n = 0
            for (k in listOf(3, 2, 1)) {
                if (i + k > qt.size) continue
                val ws = qt.subList(i, i + k).filter { it !in stop }; if (ws.isEmpty()) continue
                val head = ws.dropLast(1).joinToString(" "); val key = stems(ws.last()).map { if (head.isEmpty()) it else "$head $it" }.firstOrNull { index.containsKey(it) }
                if (key != null) { hit = index[key]; n = k; break }
            }
            if (hit != null) { pick += qt.subList(i, i + n).joinToString(" ") to hit; i += n }
            else {
                val w = qt[i]
                if (w == "my" || w == "your") { keyed[if (w == "my") "kai" else "nang"]?.let { pick += w to it }; keyed["i"]?.let { pick += "(of)" to it } }
                else if (w !in stop) pick += w to null
                i++
            }
        }
    }
    if (phrase == null && pick.none { it.second != null }) return
    val isV = { e: org.khumi.dictionary.data.Entry? -> e != null && "verb" in (e.senses.firstOrNull()?.pos ?: "") && "adverb" !in (e.senses.firstOrNull()?.pos ?: "") }
    val isQw = { e: org.khumi.dictionary.data.Entry? -> e != null && (e.senses.any { "interrogative" in it.pos } || e.headword.endsWith("?")) }
    val ordered = pick.filter { !isV(it.second) && !isQw(it.second) } + pick.filter { isV(it.second) && !isQw(it.second) }.reversed() + pick.filter { isQw(it.second) }
    val km = ordered.joinToString(" ") { (w, e) -> e?.headword ?: "[$w]" }
    androidx.compose.material3.OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("In Khumi · ခူမီးလို", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (phrase != null) {
                Text("From the phrase book", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(phrase.km, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(listOf(phrase.en, phrase.my).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            }
            if (pick.any { it.second != null }) {
                HorizontalDivider()
                Text("Word by word: “$km”", fontWeight = FontWeight.Bold)
                pick.forEach { (w, e) ->
                    Row(Modifier.fillMaxWidth().let { m -> if (e != null) m.clickable { vm.open(e.id) } else m }) {
                        Text(e?.headword ?: w, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, modifier = Modifier.width(110.dp))
                        Text(if (e == null) "no Khumi word yet" else "$w → " + (e.senses.firstOrNull { it.en.isNotBlank() || it.my.isNotBlank() }?.let { listOf(it.en, it.my).filter { x -> x.isNotBlank() }.joinToString(" · ") } ?: ""), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text("Khumi puts the verb last. Words in [brackets] are not in the dictionary yet. The phrase-book sentence is the most reliable.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
