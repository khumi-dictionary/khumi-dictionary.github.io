package org.khumi.dictionary.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.khumi.dictionary.DictionaryViewModel
import org.khumi.dictionary.data.Entry
import org.khumi.dictionary.data.Search
import org.khumi.dictionary.data.Sense

private val RightGreen = Color(0xFF2E8B57)

private fun gloss(e: Entry): String {
    val s = e.senses.firstOrNull() ?: return ""
    return listOf(s.en, s.my).filter { it.isNotBlank() }.joinToString(" · ")
}

/** One quiz question: a Khumi word and its meaning; [entryId] is set for dictionary words. */
private data class QItem(val id: String, val km: String, val ans: String, val entryId: String?)
private data class Quiz(val target: QItem, val options: List<QItem>)

/** The quiz vocabulary list (assets/quiz.json: Khumi → English). */
private fun loadQuizWords(ctx: android.content.Context): List<QItem> = runCatching {
    val arr = org.json.JSONArray(ctx.assets.open("quiz.json").bufferedReader().use { it.readText() })
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.getJSONObject(i)
        val km = o.optString("km").trim(); val en = o.optString("en").trim()
        if (km.isEmpty() || en.isEmpty()) null else QItem(o.optString("id", "qw-$i"), km, en, null)
    }
}.getOrDefault(emptyList())

private fun newQuiz(entries: List<Entry>, words: List<QItem>): Quiz? {
    val dict = entries.filter { gloss(it).isNotBlank() }.map { QItem(it.id, it.headword, gloss(it), it.id) }
    val hw = dict.map { it.km.lowercase() }.toSet()
    val groups = listOf(dict, words.filter { it.km.lowercase() !in hw }).map { g -> g.distinctBy { it.ans.lowercase() } }.filter { it.size >= 4 }
    if (groups.isEmpty()) return null
    // Pick from the vocabulary list and the dictionary in proportion to their size.
    var r = (0 until groups.sumOf { it.size }).random()
    val pool = groups.first { g -> (r < g.size).also { if (!it) r -= g.size } }
    val target = pool.random()
    val options = (pool.filter { it.id != target.id && !it.ans.equals(target.ans, true) }.shuffled().take(3) + target).shuffled()
    return Quiz(target, options)
}

/** Practice: example-sentence flashcards and a word quiz. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(vm: DictionaryViewModel) {
    val all by vm.allEntries.collectAsStateWithLifecycle()
    val entries = all.orEmpty()
    val speaker = rememberSpeaker()
    var mode by rememberSaveable { mutableStateOf("hub") }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scroll = rememberScrollState()
    val counts = remember(entries, mode) { learnCounts(ctx, vm, entries) }

    Scaffold(
        floatingActionButton = {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = { vm.newEntry() },
                containerColor = Red, contentColor = androidx.compose.ui.graphics.Color.White,
                icon = { Icon(androidx.compose.material.icons.Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add new vocabulary") },
            )
        },
        topBar = {
            TopAppBar(
                title = { Text("Practice · လေ့ကျင့်ရန်", fontFamily = Times, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { if (mode != "hub") mode = "hub" else vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        androidx.activity.compose.BackHandler(enabled = mode != "hub") { mode = "hub" }
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (mode != "hub") TextButton(onClick = { mode = "hub" }) { Text("← Practice") }
            when (mode) {
                "hub" -> {
                    Section("Your collections")
                    HubCard("🔁", Color(0xFFE8790C), "Mistakes · အမှားများ",
                        if (counts.first > 0) "Start a lesson made from the words you got wrong." else "Words you get wrong in Learn will collect here.",
                        badge = counts.first) { if (counts.first > 0) vm.learn("mistakes") }
                    HubCard("Aa", Gold, "Words · စကားလုံးများ",
                        if (counts.second > 0) "Review the Khumi words you have learned at any time." else "Finish a Learn lesson to collect its words here.",
                        badge = counts.second) { mode = "words" }
                    val sc = remember(mode) { storyCounts(ctx, vm) }
                    HubCard("📖", Gold, "Stories · ဇာတ်လမ်းများ", "Read short Khumi stories to review words in context. ${sc.first} of ${sc.second} read.") { mode = "stories" }
                    val cc = remember(mode) { comicCounts(ctx) }
                    HubCard("🎨", Band, "Comic Stories · ရုပ်ပြ ပုံပြင်များ", "Read Khumi picture stories page by page. Tap a Khumi word to see its meaning. ${cc.first} of ${cc.second} read.") { mode = "comics" }
                    Section("Grammar")
                    HubCard("Ab", Color(0xFF0B2454), "Grammar · သဒ္ဒါ", "Khumi grammar rules: word order, tenses, questions, tag questions, modal verbs and more.") { mode = "grammar" }
                    Section("Conversation")
                    HubCard("🎤", Red, "Speak · ပြောရန်", "Listen to a Khumi speaker, record yourself and compare.") { mode = "speak" }
                    HubCard("🎧", Band, "Listen · နားထောင်ရန်", "Boost your listening with an audio-only session.") { vm.learn("listen") }
                    Section("More practice")
                    HubCard("💬", Band, "Sentences · ဝါကျများ", "${vm.phrases.size} everyday sentences: read, think, then check the meaning.") { mode = "sent" }
                    HubCard("✓", Color(0xFF2E8B57), "Word quiz · စကားလုံး ပဟေဠိ", "Choose the right meaning of a Khumi word.") { mode = "quiz" }
                }
                "words" -> LearnedWords(vm, entries, speaker)
                "speak" -> SpeakPractice(vm, speaker)
                "stories" -> StoriesPractice(vm, speaker)
                "comics" -> ComicsPractice(vm, scroll)
                "grammar" -> GrammarPractice()
                "quiz" -> WordQuiz(vm, entries)
                else -> SentenceCards(vm, entries, speaker)
            }
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 21.sp, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun HubCard(icon: String, color: Color, title: String, text: String, badge: Int = 0, onClick: () -> Unit) {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth()) {
        androidx.compose.material3.Surface(
            onClick = onClick,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
                androidx.compose.foundation.layout.Box(
                    Modifier.padding(start = 12.dp).size(60.dp).background(color, androidx.compose.foundation.shape.CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    // Small looping movement for each icon (still when animations are turned off on the phone).
                    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "icon")
                    val v by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(
                        androidx.compose.animation.core.tween(if (icon == "🔁") 4000 else 2200, easing = androidx.compose.animation.core.LinearEasing)), label = "v")
                    val wave = kotlin.math.sin(v * 2 * Math.PI).toFloat()
                    Text(icon, fontSize = 26.sp, color = if (color == Gold) Band else Color.White, fontWeight = FontWeight.Bold, fontFamily = Times,
                        modifier = Modifier.graphicsLayer {
                            when (icon) {
                                "🔁" -> rotationZ = v * 360f
                                "Aa" -> rotationZ = wave * 7f
                                "🎤", "✓" -> { scaleX = 1f + 0.1f * wave; scaleY = 1f + 0.1f * wave }
                                "🎧" -> { translationY = -4f * kotlin.math.abs(wave) * density; rotationZ = wave * 5f }
                                else -> translationY = -5f * wave * density
                            }
                        })
                }
            }
        }
        if (badge > 0) Text(
            if (badge > 30) "30+" else "$badge", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.align(Alignment.TopEnd).background(Red, androidx.compose.foundation.shape.RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun SentenceCards(vm: DictionaryViewModel, entries: List<Entry>, speaker: Speaker) {
    // Phrase book first, then the example sentences of dictionary words.
    val list: List<Pair<Entry?, Sense>> = remember(entries) {
        vm.phrases.map { p ->
            null to Sense(ex = p.km, exMore = (listOf("English: ${p.en}", "Burmese: ${p.my}") + p.more.map { (label, text) -> "$label: $text" }).filter { it.substringAfter(": ").isNotBlank() }.joinToString("\n"))
        } + entries.sortedBy { Search.fold(it.headword) }.flatMap { e -> e.senses.filter { it.ex.isNotBlank() }.map { e to it } }
    }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var shown by rememberSaveable { mutableStateOf(false) }
    if (list.isEmpty()) {
        Text("No example sentences yet. Add a word with an example sentence and it will appear here.")
        return
    }
    val i = ((index % list.size) + list.size) % list.size
    val (entry, sense) = list[i]
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Sentence ${i + 1} of ${list.size} · read it, think of the meaning, then check",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(sense.ex, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp, color = MaterialTheme.colorScheme.primary)
            val khumiRec = if (entry == null) vm.phrases.firstOrNull { it.km == sense.ex }?.audio.orEmpty() else ""
            if (khumiRec.isNotBlank()) ListenButton("Listen to the Khumi") { speaker.play(khumiRec) {} }
            if (entry != null) {
                TextButton(onClick = { vm.open(entry.id) }) { Text("from the word ${entry.headword}") }
            } else {
                Text("from the phrase book", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (shown) {
                HorizontalDivider()
                Answers(sense, speaker)
            } else {
                Button(onClick = { shown = true }) { Text("Show the meaning") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(onClick = { index--; shown = false }) { Text("← Previous") }
                OutlinedButton(onClick = { index++; shown = false }) { Text("Next →") }
            }
        }
    }
}

@Composable
private fun Answers(sense: Sense, speaker: Speaker) {
    if (sense.exTr.isNotBlank()) {
        val key = if (sense.exTr.any { it in 'က'..'႟' }) "my" else "en"
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(sense.exTr, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
            if (speaker.canSpeak(key)) ListenButton("Listen to the translation") { speaker.speak(sense.exTr, key) }
        }
    }
    sense.exMore.lines().filter { it.isNotBlank() }.forEach { line ->
        val label = line.substringBefore(":", "").trim()
        val text = line.substringAfter(":", line).trim()
        val key = EXAMPLE_LABELS[label]
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (key != null) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(80.dp))
            }
            Text(if (key != null) text else line, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
            if (key != null && speaker.canSpeak(key)) ListenButton("Listen in $label") { speaker.speak(text, key) }
        }
    }
}

@Composable
private fun WordQuiz(vm: DictionaryViewModel, entries: List<Entry>) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val words = remember { loadQuizWords(ctx) }
    var quiz by remember(entries.size) { mutableStateOf(newQuiz(entries, words)) }
    var picked by remember(quiz) { mutableStateOf<Int?>(null) }
    var right by rememberSaveable { mutableIntStateOf(0) }
    var total by rememberSaveable { mutableIntStateOf(0) }
    val q = quiz
    if (q == null) {
        Text("The quiz needs at least 4 words with meanings.")
        return
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Score $right / $total", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("What does this word mean?", style = MaterialTheme.typography.titleMedium)
            Text(q.target.km, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 32.sp, color = MaterialTheme.colorScheme.primary)
            q.options.forEachIndexed { i, o ->
                val isRight = o.id == q.target.id
                val border = when {
                    picked == null -> MaterialTheme.colorScheme.outlineVariant
                    isRight -> RightGreen
                    picked == i -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
                OutlinedButton(
                    onClick = {
                        if (picked == null) {
                            picked = i
                            total++
                            if (isRight) right++
                        }
                    },
                    border = BorderStroke(if (picked != null && (isRight || picked == i)) 2.dp else 1.dp, border),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(o.ans, modifier = Modifier.fillMaxWidth()) }
            }
            val p = picked
            if (p != null) {
                val ok = q.options[p].id == q.target.id
                Text(
                    if (ok) "Correct! · မှန်ပါတယ်" else "Not quite · မှားပါတယ်",
                    fontWeight = FontWeight.Bold,
                    color = if (ok) RightGreen else MaterialTheme.colorScheme.error,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    val open = q.target.entryId
                    if (open != null) OutlinedButton(onClick = { vm.open(open) }) { Text("See the word") }
                    else Text("${q.target.km} = ${q.target.ans}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.align(Alignment.CenterVertically))
                    Button(onClick = { quiz = newQuiz(entries, words) }) { Text("Next word →") }
                }
            }
        }
    }
}
