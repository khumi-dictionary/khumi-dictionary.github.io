package org.khumi.dictionary.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.khumi.dictionary.DictionaryViewModel
import org.khumi.dictionary.data.Entry
import org.khumi.dictionary.data.Phrase
import java.time.LocalDate

// ---------- course data ----------

/** A Khumi word or sentence with its meaning. */
private data class LItem(val id: String, val km: String, val en: String, val my: String, val audio: String)

private data class LUnit(val id: String, val title: String, val my: String, val words: List<String>, val phrases: List<String>)

private data class Lesson(
    val id: String, val unit: Int, val n: Int, val review: Boolean,
    val words: List<LItem>, val phrases: List<LItem>, val practice: Boolean = false,
    /** "mistakes", "listen" or "words" for lessons started from Practice. */
    val kind: String = "",
)

private fun loadCourse(ctx: Context): List<LUnit> = runCatching {
    val arr = JSONArray(ctx.assets.open("learn.json").bufferedReader().use { it.readText() })
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val w = o.optJSONArray("words") ?: JSONArray()
        val p = o.optJSONArray("phrases") ?: JSONArray()
        LUnit(o.optString("id"), o.optString("title"), o.optString("my"),
            (0 until w.length()).map { w.getString(it) }, (0 until p.length()).map { p.getString(it) })
    }
}.getOrDefault(emptyList())

private fun wordItem(e: Entry): LItem? {
    val s = e.senses.firstOrNull { it.en.isNotBlank() || it.my.isNotBlank() } ?: return null
    val en = s.en.trim().ifEmpty { s.my.trim() }
    return LItem(e.id, e.headword, en, if (s.en.isBlank()) "" else s.my.trim(), e.audio)
}

/** Each unit is split into lessons of about five new words, then a unit review (same as the website). */
private fun buildLessons(course: List<LUnit>, entries: Map<String, Entry>, phrases: Map<String, Phrase>): List<Lesson> {
    val out = mutableListOf<Lesson>()
    course.forEachIndexed { ui, u ->
        val words = u.words.mapNotNull { entries[it]?.let(::wordItem) }
        val phr = u.phrases.mapNotNull { id -> phrases[id]?.let { LItem(it.id, it.km, it.en, it.my, it.audio) } }
        val n = maxOf(1, Math.round(words.size / 5.0).toInt())
        fun cut(l: List<LItem>, i: Int) = l.subList(Math.round(i * l.size / n.toDouble()).toInt(), Math.round((i + 1) * l.size / n.toDouble()).toInt())
        for (i in 0 until n) out += Lesson("${u.id}-${i + 1}", ui, i + 1, false, cut(words, i), cut(phr, i))
        out += Lesson("${u.id}-r", ui, n + 1, true, words, phr)
    }
    return out
}

// ---------- progress: hearts, XP, streak ----------

private const val MAX_HEARTS = 5
private const val REFILL_MS = 30 * 60 * 1000L

private class Progress(ctx: Context) {
    private val p = ctx.getSharedPreferences("learn", Context.MODE_PRIVATE)
    var done: Set<String> = p.getStringSet("done", emptySet())!!.toSet()
    var xp = p.getInt("xp", 0)
    var streak = p.getInt("streak", 0)
    var last = p.getString("last", "")!!
    var hearts = p.getInt("hearts", MAX_HEARTS)
    var heartsAt = p.getLong("heartsAt", System.currentTimeMillis())
    var mist: Set<String> = p.getStringSet("mist", emptySet())!!.toSet()
    var stories: Set<String> = p.getStringSet("stories", emptySet())!!.toSet()

    /** Records a story read to the end; returns the XP earned. */
    fun finishStory(id: String): Int {
        refresh()
        val gain = if (id in stories) 5 else 10
        xp += gain; stories = stories + id
        val today = LocalDate.now().toString()
        if (last != today) { streak = if (last == LocalDate.now().minusDays(1).toString()) streak + 1 else 1; last = today }
        save(); return gain
    }

    fun miss(id: String) { if (id.isNotEmpty()) { mist = mist + id; save() } }
    fun fix(id: String) { if (id in mist) { mist = mist - id; save() } }

    init { refresh() }

    fun refresh() {
        if (hearts < MAX_HEARTS) {
            val n = ((System.currentTimeMillis() - heartsAt) / REFILL_MS).toInt()
            if (n > 0) { hearts = minOf(MAX_HEARTS, hearts + n); heartsAt += n * REFILL_MS }
        }
        if (hearts >= MAX_HEARTS) heartsAt = System.currentTimeMillis()
        val today = LocalDate.now().toString(); val yday = LocalDate.now().minusDays(1).toString()
        if (last != today && last != yday) streak = 0
    }

    fun minutesToHeart(): Long = if (hearts >= MAX_HEARTS) 0 else maxOf(1, (heartsAt + REFILL_MS - System.currentTimeMillis() + 59_999) / 60_000)

    fun loseHeart() {
        refresh()
        if (hearts == MAX_HEARTS) heartsAt = System.currentTimeMillis()
        hearts = maxOf(0, hearts - 1); save()
    }

    /** Records a finished lesson; returns the XP earned. */
    fun finish(lesson: Lesson, mistakes: Int): Int {
        refresh()
        val gain = if (lesson.practice) 5 else 10 + if (mistakes == 0) 5 else 0
        xp += gain
        val today = LocalDate.now().toString()
        if (last != today) { streak = if (last == LocalDate.now().minusDays(1).toString()) streak + 1 else 1; last = today }
        if (lesson.practice) hearts = minOf(MAX_HEARTS, hearts + 1) else done = done + lesson.id
        if (hearts >= MAX_HEARTS) heartsAt = System.currentTimeMillis()
        save()
        return gain
    }

    fun save() {
        p.edit().putStringSet("done", done).putInt("xp", xp).putInt("streak", streak).putString("last", last)
            .putInt("hearts", hearts).putLong("heartsAt", heartsAt).putStringSet("mist", mist).putStringSet("stories", stories).apply()
    }
}

// ---------- questions ----------

private sealed interface Q
/** [toKhumi]: English shown, choose the Khumi. */
private data class Choice(val item: LItem, val opts: List<LItem>, val toKhumi: Boolean, val sentence: Boolean = false, val listen: Boolean = false) : Q
private data class Match(val pairs: List<LItem>) : Q
private data class Build(val item: LItem, val bank: List<String>) : Q

private fun lnorm(s: String) = s.lowercase().replace(Regex("[.,!?;:\"“”'’()/]"), " ").replace(Regex("\\s+"), " ").trim()
private fun ltokens(s: String) = s.split(Regex("\\s+")).map { it.trimEnd('.', ',', '!', '?', ';', ':') }.filter { it.isNotEmpty() }

private fun others(right: LItem, pool: List<LItem>, all: List<LItem>, key: (LItem) -> String): List<LItem> {
    val seen = mutableSetOf(lnorm(key(right)))
    val out = mutableListOf<LItem>()
    for (c in pool.shuffled() + all.shuffled()) {
        val k = lnorm(key(c)); if (k.isEmpty() || !seen.add(k)) continue
        out += c; if (out.size == 3) break
    }
    return out
}

private fun choice(w: LItem, pool: List<LItem>, all: List<LItem>, toKhumi: Boolean) =
    Choice(w, (others(w, pool, all) { if (toKhumi) it.km else it.en } + w).shuffled(), toKhumi)

private fun build(p: LItem, phrases: List<LItem>, allPhrases: List<LItem>): Q {
    val toks = ltokens(p.km)
    if (toks.size !in 2..8) return Choice(p, (others(p, phrases - p, allPhrases) { it.en } + p).shuffled(), false, sentence = true)
    val have = toks.map(::lnorm).toMutableSet()
    val extra = mutableListOf<String>()
    for (c in allPhrases.shuffled()) {
        for (t in ltokens(c.km)) if (extra.size < 3 && have.add(lnorm(t))) extra += t
        if (extra.size >= 3) break
    }
    return Build(p, (toks + extra).shuffled())
}

private fun makeQuestions(l: Lesson, all: List<LItem>, allPhrases: List<LItem>): List<Q> {
    val qs = mutableListOf<Q>()
    val w = l.words
    if (l.kind == "listen") {
        return (l.phrases + w).filter { it.audio.isNotBlank() }.shuffled().take(10).map { x ->
            choice(x, if (x in l.phrases) allPhrases else w, if (x in l.phrases) allPhrases else all, false).copy(listen = true)
        }
    }
    if (l.kind == "mistakes") {
        w.forEachIndexed { i, x -> qs += choice(x, all, all, i % 2 == 1) }
        l.phrases.forEach { qs += build(it, allPhrases, allPhrases) }
        return qs.shuffled().take(12)
    }
    if (l.review || l.practice) {
        w.shuffled().take(8).forEachIndexed { i, x -> qs += choice(x, w, all, i % 2 == 1) }
        if (w.size >= 3) qs.add(minOf(3, qs.size), Match(w.shuffled().take(5)))
        l.phrases.shuffled().take(3).forEach { qs += build(it, l.phrases, allPhrases) }
        return if (qs.isEmpty()) qs else listOf(qs[0]) + qs.drop(1).shuffled()
    }
    w.forEach { qs += choice(it, w, all, false) }
    if (w.size >= 3) qs += Match(w.take(5))
    w.shuffled().forEach { qs += choice(it, w, all, true) }
    l.phrases.take(3).forEach { qs += build(it, l.phrases, allPhrases) }
    return qs
}

// ---------- screen ----------

private val Green = Color(0xFF2E8B57)
private val GreenBg = Color(0xFFE3F4E8)
private val RedBg = Color(0xFFFBE4E6)
private val Grey = Color(0xFFE5E5EA)
private val Fire = Color(0xFFE8790C)

/** Learn: a path of short lessons with hearts, XP and a daily streak. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnScreen(vm: DictionaryViewModel) {
    val ctx = LocalContext.current
    val all by vm.allEntries.collectAsStateWithLifecycle()
    val baseCourse = remember { loadCourse(ctx) }
    // Words added to the dictionary later become a last "New words" unit automatically.
    val course = remember(all) {
        val used = baseCourse.flatMap { it.words }.toSet()
        val extra = all.orEmpty().filter { it.id !in used && it.senses.any { s -> s.en.isNotBlank() || s.my.isNotBlank() } }.sortedBy { it.updatedAt }.map { it.id }
        if (extra.isEmpty()) baseCourse else baseCourse + LUnit("new", "New words", "စကားလုံးသစ်များ", extra, emptyList())
    }
    val lessons = remember(all, course) {
        buildLessons(course, all.orEmpty().associateBy { it.id }, vm.phrases.associateBy { it.id })
    }
    val allWords = remember(lessons) { lessons.filter { !it.review }.flatMap { it.words } }
    val allPhrases = remember { vm.phrases.map { LItem(it.id, it.km, it.en, it.my, it.audio) } }
    val prog = remember { Progress(ctx) }
    var tick by remember { mutableIntStateOf(0) } // redraw after progress changes
    var running by remember { mutableStateOf<Lesson?>(null) }
    var noHearts by remember { mutableStateOf(false) }
    val speaker = rememberSpeaker()

    LaunchedEffect(Unit) { while (true) { delay(60_000); prog.refresh(); tick++ } }
    // A lesson asked for on the Practice page (mistakes, listening, word review).
    val pending by vm.learnKind.collectAsStateWithLifecycle()
    LaunchedEffect(pending, lessons) {
        val k = pending ?: return@LaunchedEffect
        if (lessons.isEmpty()) return@LaunchedEffect
        vm.clearLearnKind()
        val learned = lessons.filter { it.id in prog.done && !it.review }.flatMap { it.words }.distinctBy { it.id }
        running = when (k) {
            "mistakes" -> {
                val byId = (allWords + allPhrases).associateBy { it.id }
                val items = prog.mist.mapNotNull { byId[it] }
                Lesson("mistakes", -1, 0, false, items.filter { it !in allPhrases }, items.filter { it in allPhrases }, practice = true, kind = k)
            }
            "listen" -> Lesson("listen", -1, 0, false, learned, allPhrases, practice = true, kind = k)
            else -> Lesson("words", -1, 0, false, learned, emptyList(), practice = true, kind = k)
        }
    }

    fun practiceLesson(): Lesson {
        val ls = lessons.filter { it.id in prog.done && !it.review }
        val words = if (ls.isNotEmpty()) ls.flatMap { it.words } else lessons.firstOrNull()?.words.orEmpty()
        return Lesson("practice", -1, 0, false, words, ls.flatMap { it.phrases }, practice = true)
    }
    fun start(l: Lesson) {
        prog.refresh()
        if (!l.practice && prog.hearts <= 0) { noHearts = true; tick++; return }
        running = l
    }

    val r = running
    if (r != null) {
        LessonView(r, allWords, allPhrases, prog, speaker,
            onPractice = { running = null; start(practiceLesson()) },
            onClose = { val back = r.kind.isNotEmpty(); running = null; prog.refresh(); tick++; if (back) vm.practice() })
        return
    }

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
                title = { Text("Learn · သင်ယူရန်", fontFamily = Times, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                actions = { key(tick) { Stats(prog) } },
            )
        },
    ) { padding ->
        val scroll = rememberScrollState()
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(scroll).padding(16.dp)) {
            key(tick) {
                Button(onClick = { vm.newEntry() }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) { Text("+ Add new vocabulary · စကားလုံးသစ် ထည့်ရန်") }
                val doneCount = lessons.count { it.id in prog.done }
                Text("$doneCount of ${lessons.size} lessons done", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (prog.hearts < MAX_HEARTS) TextButton(onClick = { start(practiceLesson()) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text("Practise to earn a heart · next heart in ${prog.minutesToHeart()} min", color = MaterialTheme.colorScheme.primary)
                }
                LinearProgressIndicator(
                    progress = { if (lessons.isEmpty()) 0f else doneCount / lessons.size.toFloat() },
                    color = Gold, trackColor = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(10.dp),
                )
                val cur = lessons.indexOfFirst { it.id !in prog.done }
                var lastUnit = -1
                var k = 0
                lessons.forEachIndexed { i, l ->
                    if (l.unit != lastUnit) {
                        lastUnit = l.unit; k = 0
                        val u = course[l.unit]
                        Surface(color = Band, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 10.dp)) {
                            Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("UNIT ${l.unit + 1}", color = Gold, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, fontSize = 13.sp)
                                    Text(u.title, color = Color.White, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                                    Text(u.my, color = Color.White.copy(alpha = .85f), fontSize = 14.sp)
                                }
                                Text("${u.words.size} words", color = Color.White, fontSize = 13.sp,
                                    modifier = Modifier.border(1.dp, Color.White.copy(alpha = .4f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }
                    }
                    val off = listOf(0, -55, -80, -55, 0, 55, 80, 55)[k++ % 8]
                    val state = when { l.id in prog.done -> 2; i == cur -> 1; else -> 0 }
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Column(Modifier.offset(x = off.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (state == 1) Text(if (i == 0) "START HERE" else "START", color = Red, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                                modifier = Modifier.padding(bottom = 6.dp).border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 4.dp))
                            Node(state, l.review) { if (state > 0) start(l) }
                        }
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }

    if (noHearts) {
        AlertDialog(
            onDismissRequest = { noHearts = false },
            title = { Text("No hearts left") },
            text = { Text("A heart comes back every 30 minutes (next in ${prog.minutesToHeart()} min), or practise the words you already know to earn one now.\n\nနှလုံး ကုန်သွားပါပြီ။") },
            confirmButton = { Button(onClick = { noHearts = false; start(practiceLesson()) }) { Text("Practise") } },
            dismissButton = { TextButton(onClick = { noHearts = false }) { Text("OK") } },
        )
    }
}

@Composable
private fun Stats(prog: Progress) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(end = 10.dp)) {
        Text("🔥${prog.streak}", color = Fire, fontWeight = FontWeight.Bold)
        Text("⚡${prog.xp}", fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Favorite, contentDescription = "Hearts", tint = Red, modifier = Modifier.size(20.dp))
            Text("${prog.hearts}", color = Red, fontWeight = FontWeight.Bold)
        }
    }
}

/** A round lesson button: 0 locked, 1 current, 2 done. */
@Composable
private fun Node(state: Int, review: Boolean, onClick: () -> Unit) {
    val (bg, shade, fg) = when (state) {
        2 -> Triple(Gold, Color(0xFFB9AD0E), Band)
        1 -> Triple(Red, Color(0xFF8A0000), Color.White)
        else -> Triple(Grey, Color(0xFFC9C9D2), Color(0xFFA8A8B3))
    }
    val size = if (review) 78.dp else 70.dp
    Box(Modifier.size(size, size + 6.dp)) {
        Box(Modifier.align(Alignment.BottomCenter).size(size).background(shade, CircleShape))
        Box(
            Modifier.align(Alignment.TopCenter).size(size).background(bg, CircleShape).clickable(enabled = state > 0, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            val icon = when { state == 2 -> Icons.Filled.Check; state == 0 -> Icons.Filled.Lock; else -> Icons.Filled.Star }
            Icon(icon, contentDescription = when (state) { 2 -> "Done"; 0 -> "Locked"; else -> if (review) "Unit review" else "Start lesson" }, tint = fg, modifier = Modifier.size(34.dp))
        }
    }
}

// ---------- one lesson ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonView(
    lesson: Lesson, allWords: List<LItem>, allPhrases: List<LItem>, prog: Progress, speaker: Speaker,
    onPractice: () -> Unit, onClose: () -> Unit,
) {
    val qs = remember(lesson) { mutableStateListOf<Q>().apply { addAll(makeQuestions(lesson, allWords, allPhrases)) } }
    val total = remember(lesson) { qs.size }
    if (qs.isEmpty()) { LaunchedEffect(lesson) { onClose() }; return }
    var i by remember(lesson) { mutableIntStateOf(0) }
    var phase by remember(lesson) { mutableStateOf("ask") } // ask, right, wrong, end, dead
    var sel by remember(lesson) { mutableStateOf<Int?>(null) }
    val picked = remember(lesson) { mutableStateListOf<Int>() }
    val matched = remember(lesson) { mutableStateListOf<String>() }
    var left by remember(lesson) { mutableStateOf<String?>(null) }
    var bad by remember(lesson) { mutableStateOf<Pair<String, String>?>(null) }
    var mistakes by remember(lesson) { mutableIntStateOf(0) }
    var gain by remember(lesson) { mutableIntStateOf(0) }
    var hearts by remember(lesson) { mutableIntStateOf(prog.hearts) }
    var askQuit by remember { mutableStateOf(false) }
    val play: (String) -> Unit = { a -> if (a.isNotBlank()) speaker.play(a) {} }
    androidx.activity.compose.BackHandler { if (phase == "end" || phase == "dead" || i == 0) onClose() else askQuit = true }

    fun answer(ok: Boolean) {
        val q = qs[i]
        phase = if (ok) "right" else "wrong"
        val itemId = when (q) { is Choice -> q.item.id; is Build -> q.item.id; else -> "" }
        if (ok && lesson.kind == "mistakes") prog.fix(itemId)
        if (!ok) {
            prog.miss(itemId)
            mistakes++
            qs += when (q) { is Choice -> q.copy(opts = q.opts.shuffled()); is Build -> q.copy(bank = q.bank.shuffled()); else -> q }
            if (!lesson.practice) { prog.loseHeart(); hearts = prog.hearts }
        } else when (q) { is Choice -> play(q.item.audio); is Build -> play(q.item.audio); else -> {} }
    }
    fun next() {
        if (!lesson.practice && phase == "wrong" && hearts <= 0) { phase = "dead"; return }
        i++; sel = null; picked.clear(); matched.clear(); left = null; bad = null
        if (i >= qs.size) { gain = prog.finish(lesson, mistakes); hearts = prog.hearts; phase = "end" } else phase = "ask"
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 24.dp, bottom = 20.dp)) {
            IconButton(onClick = { if (phase == "end" || phase == "dead" || i == 0) onClose() else askQuit = true }) { Icon(Icons.Filled.Close, contentDescription = "Leave the lesson") }
            LinearProgressIndicator(
                progress = { ((total - (qs.size - i)).coerceIn(0, total)) / total.toFloat().coerceAtLeast(1f) },
                color = Green, trackColor = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.weight(1f).height(14.dp),
            )
            if (lesson.practice) Text("Practice", fontWeight = FontWeight.Bold)
            else Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Favorite, contentDescription = "Hearts", tint = Red, modifier = Modifier.size(22.dp))
                Text("$hearts", color = Red, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }

        if (phase == "end" || phase == "dead") {
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Spacer(Modifier.height(30.dp))
                Box(Modifier.size(110.dp).background(if (phase == "end") Gold else RedBg, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(if (phase == "end") Icons.Filled.Star else Icons.Filled.Favorite, contentDescription = null, tint = if (phase == "end") Band else Red, modifier = Modifier.size(60.dp))
                }
                if (phase == "end") {
                    Text(if (lesson.practice) "Practice complete!" else "Lesson complete!", color = Red, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 32.sp)
                    Text(if (lesson.practice) "လေ့ကျင့်မှု ပြီးပါပြီ" else "သင်ခန်းစာ ပြီးပါပြီ")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 12.dp)) {
                        ResultBox("XP", "+$gain"); ResultBox("Mistakes", "$mistakes"); ResultBox("Streak", "${prog.streak} d")
                        if (lesson.practice) ResultBox("Hearts", "${prog.hearts}")
                    }
                    if (mistakes == 0) Text("No mistakes. Excellent! · အမှားမရှိ၊ အရမ်းတော်ပါတယ်!", textAlign = TextAlign.Center)
                    Button(onClick = onClose, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Continue", fontSize = 18.sp) }
                } else {
                    Text("Out of hearts", color = Red, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 32.sp)
                    Text("နှလုံး ကုန်သွားပါပြီ")
                    Text("A heart comes back every 30 minutes, or practise to earn one now.", textAlign = TextAlign.Center)
                    Button(onClick = onPractice, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Practise to earn a heart") }
                    OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Back to the path") }
                }
            }
            return@Column
        }

        val q = qs[i]
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (q) {
                is Choice -> {
                    if (q.listen) {
                        LaunchedEffect(i, qs.size) { play(q.item.audio) }
                        Text("What do you hear? · ဘာကြားရလဲ", fontWeight = FontWeight.Bold, fontSize = 21.sp)
                        Box(Modifier.size(96.dp).background(Band, CircleShape).clickable { play(q.item.audio) }, contentAlignment = Alignment.Center) {
                            Icon(androidx.compose.ui.res.painterResource(org.khumi.dictionary.R.drawable.ic_volume), contentDescription = "Play the Khumi again", tint = Color.White, modifier = Modifier.size(48.dp))
                        }
                        if (phase != "ask") Text(q.item.km, color = Red, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    } else if (!q.toKhumi) {
                        Text(if (q.sentence) "What does this sentence mean?" else "What does this word mean?", fontWeight = FontWeight.Bold, fontSize = 21.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(q.item.km, color = Red, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = if (q.sentence) 28.sp else 36.sp)
                            if (q.item.audio.isNotBlank()) ListenButton("Listen in Khumi") { play(q.item.audio) }
                        }
                    } else {
                        Text("How do you say this in Khumi?", fontWeight = FontWeight.Bold, fontSize = 21.sp)
                        Text(q.item.en, fontFamily = Times, fontSize = 26.sp)
                        if (q.item.my.isNotBlank()) Text(q.item.my, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    q.opts.forEachIndexed { k, o ->
                        val right = o == q.item
                        val (bg, br) = when {
                            phase != "ask" && right -> GreenBg to Green
                            phase != "ask" && sel == k -> RedBg to Red
                            sel == k -> Color(0xFFE8EEF8) to Band
                            else -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.outlineVariant
                        }
                        OptionBox(bg, br, enabled = phase == "ask", onClick = { sel = k }) {
                            if (q.toKhumi) Text(o.km, fontWeight = FontWeight.Bold, fontSize = 20.sp, fontFamily = Times, color = if (bg == GreenBg || bg == RedBg || bg == Color(0xFFE8EEF8)) Color(0xFF1B1A1F) else MaterialTheme.colorScheme.onSurface)
                            else Column {
                                Text(o.en, fontSize = 18.sp, fontFamily = Times, color = if (bg == GreenBg || bg == RedBg || bg == Color(0xFFE8EEF8)) Color(0xFF1B1A1F) else MaterialTheme.colorScheme.onSurface)
                                if (o.my.isNotBlank()) Text(o.my, fontSize = 13.sp, color = Color(0xFF5B5A66))
                            }
                        }
                    }
                }
                is Match -> {
                    Text("Match the pairs · တွဲပါ", fontWeight = FontWeight.Bold, fontSize = 21.sp)
                    val a = remember(q, i) { q.pairs.shuffled() }
                    val b = remember(q, i) { q.pairs.shuffled() }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            a.forEach { p ->
                                val m = p.id in matched
                                val (bg, br) = when { m -> GreenBg to Green; bad?.first == p.id -> RedBg to Red; left == p.id -> Color(0xFFE8EEF8) to Band; else -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.outlineVariant }
                                OptionBox(bg, br, enabled = !m && phase == "ask", onClick = { left = p.id; bad = null }) {
                                    Text(p.km, fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 18.sp, color = if (bg == MaterialTheme.colorScheme.surface) MaterialTheme.colorScheme.onSurface else Color(0xFF1B1A1F))
                                }
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            b.forEach { p ->
                                val m = p.id in matched
                                val (bg, br) = when { m -> GreenBg to Green; bad?.second == p.id -> RedBg to Red; else -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.outlineVariant }
                                OptionBox(bg, br, enabled = !m && phase == "ask", onClick = {
                                    val l = left ?: return@OptionBox
                                    val lp = q.pairs.first { it.id == l }
                                    if (p.id == l || lnorm(p.en) == lnorm(lp.en)) {
                                        matched += l; matched += p.id; left = null; bad = null
                                        if (q.pairs.all { it.id in matched }) phase = "right"
                                    } else { prog.miss(l); bad = l to p.id; left = null }
                                }) {
                                    Column {
                                        Text(p.en, fontFamily = Times, fontSize = 16.sp, color = if (bg == MaterialTheme.colorScheme.surface) MaterialTheme.colorScheme.onSurface else Color(0xFF1B1A1F))
                                        if (p.my.isNotBlank()) Text(p.my, fontSize = 12.sp, color = Color(0xFF5B5A66))
                                    }
                                }
                            }
                        }
                    }
                }
                is Build -> {
                    Text("Write this in Khumi", fontWeight = FontWeight.Bold, fontSize = 21.sp)
                    Text(q.item.en, fontFamily = Times, fontSize = 24.sp)
                    if (q.item.my.isNotBlank()) Text(q.item.my, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (picked.isEmpty()) Text("Tap the words below in the right order", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        picked.toList().forEach { k -> Tile(q.bank[k], used = false, enabled = phase == "ask") { picked.remove(k) } }
                    }
                    androidx.compose.material3.HorizontalDivider()
                    FlowRow(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        q.bank.forEachIndexed { k, t -> Tile(t, used = k in picked, enabled = phase == "ask" && k !in picked) { picked += k } }
                    }
                }
            }
        }

        // Bottom bar: Check, or the result with Continue.
        if (phase == "ask") {
            if (q !is Match) Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                OutlinedButton(onClick = { answer(false) }) { Text("Skip") }
                Button(
                    onClick = {
                        when (q) {
                            is Choice -> answer(sel != null && q.opts[sel!!] == q.item)
                            is Build -> answer(lnorm(picked.joinToString(" ") { q.bank[it] }) == lnorm(ltokens(q.item.km).joinToString(" ")))
                            else -> {}
                        }
                    },
                    enabled = when (q) { is Choice -> sel != null; is Build -> picked.isNotEmpty(); else -> false },
                    modifier = Modifier.height(52.dp),
                ) { Text("Check", fontSize = 18.sp, modifier = Modifier.padding(horizontal = 24.dp)) }
            }
        } else {
            val ok = phase == "right"
            val sol = when (q) { is Choice -> if (q.toKhumi) q.item.km else q.item.en; is Build -> q.item.km; else -> "" }
            Surface(color = if (ok) GreenBg else RedBg, shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (ok) "Correct! · မှန်ပါတယ်" else "Correct answer:", color = if (ok) Color(0xFF1F6B40) else Red, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    if (!ok && sol.isNotBlank()) Text(sol, color = Color(0xFF1B1A1F), fontSize = 17.sp)
                    Button(
                        onClick = { next() },
                        colors = ButtonDefaults.buttonColors(containerColor = if (ok) Green else Red),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text("Continue", fontSize = 18.sp) }
                }
            }
        }
    }

    if (askQuit) {
        AlertDialog(
            onDismissRequest = { askQuit = false },
            title = { Text("Leave the lesson?") },
            text = { Text("Your progress in this lesson will be lost.") },
            confirmButton = { TextButton(onClick = { askQuit = false; onClose() }) { Text("Leave") } },
            dismissButton = { Button(onClick = { askQuit = false }) { Text("Keep learning") } },
        )
    }
}

@Composable
private fun OptionBox(bg: Color, border: Color, enabled: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(
        color = bg, shape = RoundedCornerShape(14.dp), border = BorderStroke(2.dp, border),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = enabled, onClick = onClick),
    ) { Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.CenterStart) { content() } }
}

@Composable
private fun Tile(text: String, used: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (used) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp), border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
    ) { Text(text, fontFamily = Times, fontSize = 19.sp, color = if (used) Color.Transparent else MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) }
}

@Composable
private fun ResultBox(label: String, value: String) {
    Column(
        Modifier.border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label.uppercase(), fontSize = 11.sp, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 20.sp)
    }
}

// ---------- used by the Practice page ----------

/** Number of mistakes to practise and words learned so far. */
internal fun learnCounts(ctx: Context, vm: DictionaryViewModel, entries: List<Entry>): Pair<Int, Int> {
    val prog = Progress(ctx)
    val lessons = buildLessons(loadCourse(ctx), entries.associateBy { it.id }, vm.phrases.associateBy { it.id })
    val learned = lessons.filter { it.id in prog.done && !it.review }.flatMap { it.words }.distinctBy { it.id }
    val known = (lessons.flatMap { it.words }.map { it.id } + vm.phrases.map { it.id }).toSet()
    return prog.mist.count { it in known } to learned.size
}

/** The words from finished lessons, with a button to review them. */
@Composable
internal fun LearnedWords(vm: DictionaryViewModel, entries: List<Entry>, speaker: Speaker) {
    val ctx = LocalContext.current
    val words = remember(entries) {
        val prog = Progress(ctx)
        buildLessons(loadCourse(ctx), entries.associateBy { it.id }, vm.phrases.associateBy { it.id })
            .filter { it.id in prog.done && !it.review }.flatMap { it.words }.distinctBy { it.id }
    }
    if (words.isEmpty()) {
        Text("No words yet. Finish a lesson in Learn and its words will appear here.")
        Button(onClick = { vm.learn() }) { Text("Go to Learn") }
        return
    }
    Text("${words.size} words learned", color = MaterialTheme.colorScheme.onSurfaceVariant)
    Button(onClick = { vm.learn("words") }) { Text("Review these words") }
    words.forEach { w ->
        Surface(shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().clickable { vm.open(w.id) }) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(w.km, color = Red, fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 19.sp)
                if (w.audio.isNotBlank()) ListenButton("Listen in Khumi") { speaker.play(w.audio) {} }
                Spacer(Modifier.size(8.dp))
                Text(listOf(w.en, w.my).filter { it.isNotBlank() }.joinToString(" · "), modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Speak: hear a Khumi speaker, record yourself and play both. */
@Composable
internal fun SpeakPractice(vm: DictionaryViewModel, speaker: Speaker) {
    val ctx = LocalContext.current
    val list = remember { vm.phrases.filter { it.audio.isNotBlank() }.ifEmpty { vm.phrases } }
    if (list.isEmpty()) { Text("No sentences yet."); return }
    var idx by remember { mutableIntStateOf(0) }
    var recording by remember { mutableStateOf(false) }
    var hasMine by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val recorder = remember { mutableStateOf<android.media.MediaRecorder?>(null) }
    val mine = remember { mutableStateOf<android.media.MediaPlayer?>(null) }
    val file = remember { java.io.File(ctx.cacheDir, "my-voice.m4a") }

    fun stop() {
        recorder.value?.let { r -> runCatching { r.stop() }; r.release() }
        recorder.value = null
        if (recording) { recording = false; hasMine = file.length() > 0; msg = if (hasMine) "Now play your voice and compare it with the speaker." else "" }
    }
    fun start() {
        runCatching {
            mine.value?.release(); mine.value = null
            @Suppress("DEPRECATION")
            val r = if (android.os.Build.VERSION.SDK_INT >= 31) android.media.MediaRecorder(ctx) else android.media.MediaRecorder()
            r.setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
            r.setOutputFile(file.absolutePath)
            r.prepare(); r.start()
            recorder.value = r; recording = true; msg = "Recording… say the sentence, then tap Stop."
        }.onFailure { msg = "Could not use the microphone." }
    }
    val askMic = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) start() else msg = "Allow the microphone to record yourself."
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { stop(); mine.value?.release() } }

    val p = list[((idx % list.size) + list.size) % list.size]
    Text("Sentence ${((idx % list.size) + list.size) % list.size + 1} of ${list.size} · listen, then say it aloud", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    Text(p.km, color = Red, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 30.sp)
    Text(p.en, fontFamily = Times, fontSize = 22.sp)
    if (p.my.isNotBlank()) Text(p.my, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (p.audio.isNotBlank()) OutlinedButton(onClick = { speaker.play(p.audio) {} }, modifier = Modifier.fillMaxWidth()) { Text("🔊 Listen to the speaker") }
    Button(
        onClick = {
            if (recording) stop()
            else if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) start()
            else askMic.launch(android.Manifest.permission.RECORD_AUDIO)
        },
        colors = ButtonDefaults.buttonColors(containerColor = if (recording) Color(0xFF2E2F38) else Red),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) { Text(if (recording) "■ Stop recording" else "🎤 Record yourself", fontSize = 17.sp) }
    if (hasMine && !recording) OutlinedButton(onClick = {
        mine.value?.release()
        mine.value = android.media.MediaPlayer().apply { runCatching { setDataSource(file.absolutePath); prepare(); start() } }
    }, modifier = Modifier.fillMaxWidth()) { Text("▶ Play my voice") }
    if (msg.isNotBlank()) Text(msg, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        OutlinedButton(onClick = { stop(); hasMine = false; msg = ""; idx-- }) { Text("← Previous") }
        OutlinedButton(onClick = { stop(); hasMine = false; msg = ""; idx++ }) { Text("Next →") }
    }
}

// ---------- stories ----------

private data class StoryLine(val who: Int, val p: Phrase)
private data class Story(val id: String, val title: String, val my: String, val people: List<String>, val lines: List<StoryLine>)

private fun loadStories(ctx: Context, phrases: List<Phrase>): List<Story> = runCatching {
    val byId = phrases.associateBy { it.id }
    val arr = JSONArray(ctx.assets.open("stories.json").bufferedReader().use { it.readText() })
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        val ppl = o.optJSONArray("people") ?: JSONArray()
        val ls = o.optJSONArray("lines") ?: JSONArray()
        Story(o.optString("id"), o.optString("title"), o.optString("my"),
            (0 until ppl.length()).map { ppl.getString(it) }.ifEmpty { listOf("A", "B") },
            (0 until ls.length()).mapNotNull { k -> val l = ls.getJSONObject(k); byId[l.optString("ph")]?.let { StoryLine(if (l.optInt("who") == 1) 1 else 0, it) } })
    }.filter { it.lines.isNotEmpty() }
}.getOrDefault(emptyList())

private data class ReadStory(val id: String, val title: String, val paras: List<String>, val short: Boolean = false, val sub: String = "", val credit: String = "", val parasEn: List<String> = emptyList(), val parasMy: List<String> = emptyList(), val bib: BibBook? = null, val bibN: Int = -1)

/** Khumi Bible: whole books (Genesis, Exodus…) from bible.json, read chapter by chapter. Headings start with "## ". */
private class BibChapter(val n: Int, val sub: String, val paras: List<String>)
private class BibBook(val id: String, val km: String, val en: String, val my: String, val intro: List<String>, val chapters: List<BibChapter>) {
    fun read(n: Int): ReadStory? {
        val c = chapters.firstOrNull { it.n == n }
        if (n == 0 && intro.isEmpty() || n != 0 && c == null) return null
        return ReadStory("$id-$n", if (n == 0) "$km · Angchei i Leu" else "$km $n", if (n == 0) intro else c!!.paras, credit = "Source: Khumi Bible (Khumi Common Language Bible), Bible Society of Myanmar", bib = this, bibN = n)
    }
}

private fun loadBible(ctx: Context): List<BibBook> = runCatching {
    val o = org.json.JSONObject(ctx.assets.open("bible.json").bufferedReader().use { it.readText() })
    val bs = o.getJSONArray("books")
    fun strs(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }
    (0 until bs.length()).map { bs.getJSONObject(it) }.map { b ->
        val cs = b.getJSONArray("chapters")
        BibBook(b.optString("id"), b.optString("km"), b.optString("en"), b.optString("my"), strs(b.optJSONArray("intro")),
            (0 until cs.length()).map { cs.getJSONObject(it) }.map { BibChapter(it.optInt("n"), it.optString("sub"), strs(it.optJSONArray("paras"))) })
    }.filter { it.chapters.isNotEmpty() }
}.getOrDefault(emptyList())

private fun loadReads(ctx: Context): List<ReadStory> = runCatching {
    val arr = JSONArray(ctx.assets.open("stories.json").bufferedReader().use { it.readText() })
    (0 until arr.length()).map { arr.getJSONObject(it) }.filter { it.optString("kind") == "read" || it.optString("kind") == "short" }.map { o ->
        fun list(k: String): List<String> { val a = o.optJSONArray(k) ?: JSONArray(); return (0 until a.length()).map { a.getString(it) } }
        ReadStory(o.optString("id"), o.optString("title"), list("paras"), o.optString("kind") == "short",
            listOf(o.optString("en"), o.optString("my")).filter { it.isNotBlank() }.joinToString(" · "), o.optString("credit"), list("parasEn"), list("parasMy"))
    }.filter { it.paras.isNotEmpty() }.sortedBy { if (it.short) 0 else 1 }
}.getOrDefault(emptyList())

internal fun storyCounts(ctx: Context, vm: DictionaryViewModel): Pair<Int, Int> {
    val ids = loadStories(ctx, vm.phrases).map { it.id } + loadReads(ctx).map { it.id }
    val done = Progress(ctx).stories
    return ids.count { it in done } to ids.size
}

// ---------- comic stories ----------

private class ComicPage(val alt: String, val km: List<String>, val en: List<String>, val my: List<String>)
private class Comic(val id: String, val dir: String, val title: String, val en: String, val my: String, val credit: String, val pages: List<ComicPage>)

/** Picture stories; text in comics.json, pictures in <dir>/cover.webp, <dir>/1.webp … (shared with the website: docs/comics). */
private fun loadComics(ctx: Context): List<Comic> = runCatching {
    val arr = JSONArray(ctx.assets.open("comics.json").bufferedReader().use { it.readText() })
    fun strs(a: JSONArray?) = if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }
    (0 until arr.length()).map { arr.getJSONObject(it) }.map { o ->
        val ps = o.getJSONArray("pages")
        Comic(o.optString("id"), o.optString("dir"), o.optString("title"), o.optString("en"), o.optString("my"), o.optString("credit"),
            (0 until ps.length()).map { ps.getJSONObject(it) }.map { ComicPage(it.optString("alt"), strs(it.optJSONArray("km")), strs(it.optJSONArray("en")), strs(it.optJSONArray("my"))) })
    }.filter { it.pages.isNotEmpty() }
}.getOrDefault(emptyList())

internal fun comicCounts(ctx: Context): Pair<Int, Int> {
    val ids = loadComics(ctx).map { it.id }
    val done = Progress(ctx).stories
    return ids.count { it in done } to ids.size
}

@Composable
private fun ComicPicture(path: String, alt: String, ratio: Float, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bmp = remember(path) { runCatching { ctx.assets.open(path).use { android.graphics.BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull() }
    if (bmp != null) Image(bmp, contentDescription = alt, contentScale = ContentScale.Crop, modifier = modifier.fillMaxWidth().aspectRatio(ratio))
}

/** Comic Stories: choose a cover, then read page by page: picture, Khumi text (tap a word), English and Burmese. */
@Composable
internal fun ComicsPractice(vm: DictionaryViewModel, scroll: ScrollState) {
    val ctx = LocalContext.current
    val comics = remember { loadComics(ctx) }
    var curId by rememberSaveable { mutableStateOf("") }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var tr by rememberSaveable { mutableStateOf(true) }
    val c = comics.firstOrNull { it.id == curId }
    LaunchedEffect(curId, page) { scroll.scrollTo(0) }
    if (c == null) {
        val done = remember(curId) { Progress(ctx).stories }
        Text("Comic Stories · ရုပ်ပြ ပုံပြင်များ", fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 24.sp)
        Text("Khumi picture stories, page by page. Choose a story · ပုံပြင်ကို ရွေးပါ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        comics.chunked(2).forEach { two ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                two.forEach { x ->
                    Surface(onClick = { page = 0; curId = x.id }, shape = RoundedCornerShape(18.dp), border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.weight(1f)) {
                        Column {
                            ComicPicture("${x.dir}/cover.webp", "Cover: ${x.title}", 720f / 1018f)
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(x.title, color = Red, fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 18.sp)
                                Text(x.en, fontSize = 14.sp)
                                Text(x.my, fontSize = 14.sp)
                                Text("${x.pages.size} pages" + (if (x.id in done) " · ✓ read" else ""), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (two.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Text("Editor and publisher: J.W.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    androidx.activity.compose.BackHandler { if (page > 0) page-- else curId = "" }
    val n = c.pages.size
    Text(c.title, fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 26.sp)
    Text("${c.en} · ${c.my}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
    LinearProgressIndicator(progress = { page / n.toFloat() }, color = Gold, trackColor = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.fillMaxWidth().height(8.dp))
    val p = c.pages.getOrNull(page - 1)
    if (p == null) ComicPicture("${c.dir}/cover.webp", "Cover: ${c.title}", 720f / 1018f, Modifier.clip(RoundedCornerShape(18.dp)))
    else {
        ComicPicture("${c.dir}/$page.webp", p.alt, 1080f / 620f, Modifier.clip(RoundedCornerShape(18.dp)))
        key(page) { ReadParas(vm, p.km) }
        if (tr) {
            Spacer(Modifier.fillMaxWidth().height(3.dp).background(Band))
            p.en.forEach { Text(it, fontFamily = Times, fontSize = 17.sp) }
            Spacer(Modifier.fillMaxWidth().height(3.dp).background(Red))
            p.my.forEach { Text(it, fontSize = 16.sp, lineHeight = 28.sp) }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { if (page > 0) page-- }, enabled = page > 0) { Text("← Back") }
        Text(if (page > 0) "$page / $n" else "$n pages", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (page < n) Button(onClick = { page++ }) { Text(if (page > 0) "Next →" else "Start →") }
        else Button(onClick = {
            val g = Progress(ctx).finishStory(c.id)
            android.widget.Toast.makeText(ctx, "Well done! +$g XP", android.widget.Toast.LENGTH_SHORT).show()
            curId = ""; page = 0
        }) { Text("Finish") }
    }
    if (p != null) {
        Text("Tap a Khumi word to see its meaning · စကားလုံးကို နှိပ်ပါ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        TextButton(onClick = { tr = !tr }) { Text(if (tr) "Hide English · မြန်မာ" else "Show English · မြန်မာ") }
    }
    TextButton(onClick = { curId = ""; page = 0 }) { Text("← All comic stories") }
    Text(c.credit + ".", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    Spacer(Modifier.height(72.dp))
}

private class StoryQ(val km: String, val right: String, val opts: List<String>)

/** Stories: short conversations made of real Khumi sentences, with questions on the way. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StoriesPractice(vm: DictionaryViewModel, speaker: Speaker) {
    val ctx = LocalContext.current
    val stories = remember { loadStories(ctx, vm.phrases) }
    val reads = remember { loadReads(ctx) }
    var cur by remember { mutableStateOf<Story?>(null) }
    var reading by remember { mutableStateOf<ReadStory?>(null) }
    var ver by remember { mutableIntStateOf(0) }
    val bible = remember { loadBible(ctx) }
    var book by remember { mutableStateOf<BibBook?>(null) }
    val rd = reading
    if (rd != null) {
        val already = remember(rd) { rd.id in Progress(ctx).stories }
        Text(rd.title, fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 26.sp)
        Text("Tap a word to see the meaning · စကားလုံးကို နှိပ်ပါ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        ReadParas(vm, rd.paras)
        if (rd.parasEn.isNotEmpty()) {
            var tr by remember(rd) { mutableStateOf(false) }
            TextButton(onClick = { tr = !tr }) { Text(if (tr) "Hide English · မြန်မာ" else "Show English · မြန်မာ") }
            if (tr) { rd.parasEn.forEach { Text(it, fontFamily = Times, fontSize = 17.sp) }; rd.parasMy.forEach { Text(it, fontSize = 16.sp) } }
        }
        Text(if (rd.credit.isNotBlank()) rd.credit + "." else "Publisher: Khumi Baibul Achih.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Button(onClick = {
            val g = Progress(ctx).finishStory(rd.id)
            android.widget.Toast.makeText(ctx, "Well done! +$g XP", android.widget.Toast.LENGTH_SHORT).show()
            reading = null; ver++
        }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(if (already) "Read again · +5 XP" else "I finished reading · +10 XP") }
        val bb = rd.bib
        if (bb != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { reading = null }) { Text("← Chapters") }
                if (rd.bibN > 0) bb.read(rd.bibN - 1)?.let { p -> TextButton(onClick = { reading = p }) { Text("← " + (if (rd.bibN == 1) "Intro" else "${rd.bibN - 1}")) } }
                bb.read(rd.bibN + 1)?.let { n -> TextButton(onClick = { reading = n }) { Text("${rd.bibN + 1} →") } }
            }
        } else TextButton(onClick = { reading = null }) { Text("← All stories") }
        return
    }
    val bk = book
    if (bk != null) {
        val done = remember(ver, bk) { Progress(ctx).stories }
        Text(bk.km, fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 26.sp)
        Text("${bk.en} · ${bk.my} · ${bk.chapters.size} chapters. Choose a chapter · အခန်းကို ရွေးပါ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        if (bk.intro.isNotEmpty()) OutlinedButton(onClick = { reading = bk.read(0) }, modifier = Modifier.fillMaxWidth()) { Text((if ("${bk.id}-0" in done) "✓ " else "") + "Angchei i Leu · Introduction") }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            bk.chapters.forEach { c ->
                Surface(onClick = { reading = bk.read(c.n) }, shape = RoundedCornerShape(14.dp), color = if ("${bk.id}-${c.n}" in done) Gold else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.size(width = 60.dp, height = 52.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text("${c.n}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = if ("${bk.id}-${c.n}" in done) Band else MaterialTheme.colorScheme.onSurface) }
                }
            }
        }
        Text("Source: Khumi Bible (Khumi Common Language Bible), Bible Society of Myanmar.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        TextButton(onClick = { book = null }) { Text("← All stories") }
        return
    }
    val s = cur
    if (s == null) {
        val done = remember(ver) { Progress(ctx).stories }
        if (reads.isNotEmpty()) {
            reads.forEachIndexed { i, st ->
                if (i == 0 && st.short) {
                    Text("Khumi short stories · ခူမီး ပုံပြင်တိုများ", fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 20.sp)
                    Text("Editor and publisher: J.W.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!st.short && (i == 0 || reads[i - 1].short) && bible.isNotEmpty()) {
                    Text("Khumi Baibul · ခူမီး သမ္မာကျမ်းစာ", fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 20.sp, modifier = Modifier.padding(top = 10.dp))
                    Text("Whole books of the Bible in Khumi, chapter by chapter. Source: Khumi Bible (Khumi Common Language Bible), Bible Society of Myanmar.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    bible.forEach { b ->
                        val n = done.count { it.startsWith(b.id + "-") && it != b.id + "-0" }
                        Surface(onClick = { book = b }, shape = RoundedCornerShape(18.dp), border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(56.dp).background(if (n >= b.chapters.size) Gold else MaterialTheme.colorScheme.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                                    Text(if (n >= b.chapters.size) "✓" else "📜", fontSize = 24.sp, color = Band, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.size(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(b.km, fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 19.sp)
                                    Text("${b.en} · ${b.my}", fontSize = 14.sp)
                                    Text("${b.chapters.size} chapters" + (if (n > 0) " · $n read" else ""), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                if (!st.short && (i == 0 || reads[i - 1].short)) Text("Khumi Achih · Bible stories", fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 20.sp, modifier = Modifier.padding(top = 10.dp))
                Surface(onClick = { reading = st }, shape = RoundedCornerShape(18.dp), border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(56.dp).background(if (st.id in done) Gold else MaterialTheme.colorScheme.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                            Text(if (st.id in done) "✓" else "📖", fontSize = 24.sp, color = Band, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.size(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(st.title, fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 19.sp)
                            if (st.sub.isNotBlank()) Text(st.sub, fontSize = 14.sp)
                            Text("${st.paras.joinToString(" ").split(Regex("\\s+")).size} words", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Text("Conversations", fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 20.sp, modifier = Modifier.padding(top = 10.dp))
        }
        Text("Short conversations with real Khumi sentences. Tap a sentence to see its meaning.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        stories.forEach { st ->
            Surface(
                onClick = { cur = st }, shape = RoundedCornerShape(18.dp),
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(56.dp).background(if (st.id in done) Gold else MaterialTheme.colorScheme.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                        Text(if (st.id in done) "✓" else "📖", fontSize = 24.sp, color = Band, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.size(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(st.title, fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 19.sp)
                        Text(st.my, fontSize = 14.sp)
                        Text("${st.lines.size} lines", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        return
    }

    var shown by remember(s) { mutableIntStateOf(1) }
    val open = remember(s) { mutableStateListOf<Int>() }
    var q by remember(s) { mutableStateOf<StoryQ?>(null) }
    var qOk by remember(s) { mutableStateOf(false) }
    val wrong = remember(s) { mutableStateListOf<String>() }
    var gain by remember(s) { mutableIntStateOf(-1) }
    LaunchedEffect(s, shown) { val a = s.lines[shown - 1].p.audio; if (a.isNotBlank()) speaker.play(a) {} }

    Text(s.title, fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 24.sp)
    Text(s.my)
    LinearProgressIndicator(progress = { shown / s.lines.size.toFloat() }, color = Gold, trackColor = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.fillMaxWidth().height(10.dp))
    if (gain >= 0) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.height(20.dp))
            Box(Modifier.size(100.dp).background(Gold, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Star, contentDescription = null, tint = Band, modifier = Modifier.size(56.dp)) }
            Text("Story complete!", color = Red, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 30.sp)
            Text("ဇာတ်လမ်း ဖတ်ပြီးပါပြီ")
            Text("+$gain XP", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Button(onClick = { cur = null; ver++ }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Back to stories") }
        }
        return
    }
    s.lines.take(shown).forEachIndexed { k, l ->
        val right = l.who == 1
        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (right) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.Top) {
            if (!right) Avatar(s.people[l.who], Red)
            Surface(
                shape = RoundedCornerShape(16.dp), border = BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant),
                color = if (right) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(horizontal = 8.dp).fillMaxWidth(0.8f).clickable { if (k in open) open.remove(k) else open += k },
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(s.people[l.who], fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(l.p.km, fontFamily = Times, fontSize = 20.sp, modifier = Modifier.weight(1f, fill = false))
                        if (l.p.audio.isNotBlank()) ListenButton("Listen in Khumi") { speaker.play(l.p.audio) {} }
                    }
                    if (k in open) {
                        Text(l.p.en, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (l.p.my.isNotBlank()) Text(l.p.my, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    }
                }
            }
            if (right) Avatar(s.people[l.who], Band)
        }
    }
    val qq = q
    if (qq != null) {
        androidx.compose.material3.HorizontalDivider(Modifier.padding(vertical = 6.dp))
        Text("What does “${qq.km}” mean?", fontWeight = FontWeight.Bold, fontSize = 19.sp)
        qq.opts.forEach { o ->
            val isRight = o == qq.right
            val (bg, br) = when { qOk && isRight -> GreenBg to Green; o in wrong -> RedBg to Red; else -> MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.outlineVariant }
            OptionBox(bg, br, enabled = !qOk && o !in wrong, onClick = { if (isRight) qOk = true else wrong += o }) {
                Text(o, fontFamily = Times, fontSize = 17.sp, color = if (bg == MaterialTheme.colorScheme.surface) MaterialTheme.colorScheme.onSurface else Color(0xFF1B1A1F))
            }
        }
        if (qOk) Text("Correct! · မှန်ပါတယ်", color = Green, fontWeight = FontWeight.Bold)
        else if (wrong.isNotEmpty()) Text("Try again · ထပ်ကြိုးစားပါ", color = Red, fontWeight = FontWeight.Bold)
    }
    Button(
        enabled = qq == null || qOk,
        onClick = {
            if (qq == null && (shown % 2 == 0 || shown == s.lines.size)) {
                val line = s.lines[shown - 1].p
                val others = (s.lines.map { it.p.en } + vm.phrases.map { it.en }).shuffled().filter { lnorm(it) != lnorm(line.en) }
                val opts = mutableListOf(line.en)
                for (o in others) { if (opts.none { lnorm(it) == lnorm(o) }) opts += o; if (opts.size == 3) break }
                q = StoryQ(line.km, line.en, opts.shuffled()); qOk = false; wrong.clear()
            } else {
                q = null
                if (shown >= s.lines.size) gain = Progress(ctx).finishStory(s.id) else shown++
            }
        },
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) { Text("Continue", fontSize = 18.sp) }
    TextButton(onClick = { cur = null; ver++ }) { Text("← All stories") }
}

@Composable
private fun Avatar(name: String, color: Color) {
    Box(Modifier.size(40.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.take(1), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

private fun rdKey(s: String) = s.lowercase().replace(Regex("[“”\"'‘’.,!?;:()\\[\\]…]"), "").replace(Regex("\\s+"), " ").trim()

/** Khumi text; tapping a word shows its meaning from the dictionary. */
@Composable
private fun ReadParas(vm: DictionaryViewModel, paras: List<String>) {
    val allE by vm.allEntries.collectAsStateWithLifecycle()
    val index = remember(allE) { allE.orEmpty().groupBy { rdKey(it.headword) } }
    var shown by remember { mutableStateOf<Pair<String, List<Entry>>?>(null) }
    paras.forEach { para -> if (para.startsWith("## ")) Text(para.drop(3), fontWeight = FontWeight.Bold, fontFamily = Times, fontSize = 21.sp, color = Red, modifier = Modifier.padding(top = 10.dp)) else TapWords(para) { w, next, prev ->
        fun find(t: String): List<Entry> { val k = rdKey(t); return index[k] ?: (if (k.endsWith("chi")) index[k.dropLast(3)] else null) ?: emptyList() }
        shown = when {
            next != null && find("$w $next").isNotEmpty() -> "$w $next" to find("$w $next")
            prev != null && find("$prev $w").isNotEmpty() -> "$prev $w" to find("$prev $w")
            else -> w to find(w)
        }
    } }
    shown?.let { (w, list) ->
        AlertDialog(
            onDismissRequest = { shown = null },
            title = { Text(if (list.isEmpty()) rdKey(w) else list.first().headword, color = Red, fontFamily = Times, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (list.isEmpty()) Text("Not in the dictionary yet.")
                    list.forEach { e -> e.senses.filter { it.en.isNotBlank() || it.my.isNotBlank() }.forEachIndexed { i, sn ->
                        Text("${i + 1}. " + listOf(sn.pos, listOf(sn.en, sn.my).filter { it.isNotBlank() }.joinToString(" · ")).filter { it.isNotBlank() }.joinToString("  "))
                    } }
                }
            },
            confirmButton = { TextButton(onClick = { shown = null }) { Text("Close") } },
            dismissButton = { if (list.isNotEmpty()) TextButton(onClick = { val id = list.first().id; shown = null; vm.open(id) }) { Text("Open word") } },
        )
    }
}

/** A paragraph where tapping a word reports it, with the next and previous word for two-word entries. */
@Composable
private fun TapWords(text: String, onWord: (String, String?, String?) -> Unit) {
    var layout by remember { mutableStateOf<androidx.compose.ui.text.TextLayoutResult?>(null) }
    Text(
        text, fontFamily = Times, fontSize = 20.sp, lineHeight = 32.sp,
        onTextLayout = { layout = it },
        modifier = Modifier.pointerInput(text) {
            detectTapGestures { pos ->
                val l = layout ?: return@detectTapGestures
                val off = l.getOffsetForPosition(pos)
                var a = off.coerceIn(0, text.length); var b = a
                while (a > 0 && !text[a - 1].isWhitespace()) a--
                while (b < text.length && !text[b].isWhitespace()) b++
                if (a == b) return@detectTapGestures
                val next = Regex("^\\s+(\\S+)").find(text.substring(b))?.groupValues?.get(1)
                val prev = Regex("(\\S+)\\s+$").find(text.substring(0, a))?.groupValues?.get(1)
                onWord(text.substring(a, b), next, prev)
            }
        },
    )
}
