package org.khumi.dictionary.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.khumi.dictionary.DictionaryViewModel
import org.khumi.dictionary.data.Entry
import org.khumi.dictionary.data.OTHER_LANGS
import java.text.Normalizer

internal data class VItem(val kind: String, val km: String, val tr: Map<String, String>, val entry: Entry?, val audio: String = "")

private val V_LANGS: List<Pair<String, String>> =
    listOf("km" to "Khumi (type)", "en" to "English", "my" to "Burmese") + OTHER_LANGS.map { it.key to it.english }

internal fun vName(k: String) = V_LANGS.firstOrNull { it.first == k }?.second?.removeSuffix(" (type)") ?: k

internal fun norm(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFC)
        .replace(Regex("[\\p{P}\\p{S}]"), " ").replace(Regex("\\s+"), " ").trim()

private fun bigrams(s: String): Map<String, Int> {
    val t = s.replace(" ", "")
    if (t.length == 1) return mapOf(t to 1)
    val out = HashMap<String, Int>()
    for (i in 0 until t.length - 1) { val g = t.substring(i, i + 2); out[g] = (out[g] ?: 0) + 1 }
    return out
}

internal fun similar(a: String, b: String): Double {
    if (a.isEmpty() || b.isEmpty()) return 0.0
    if (a == b) return 1.0
    val bonus = when {
        a.length >= 3 && " $b ".contains(" $a ") -> 0.25
        b.length >= 3 && " $a ".contains(" $b ") -> 0.15
        else -> 0.0
    }
    val x = bigrams(a); val y = bigrams(b)
    val inter = x.entries.sumOf { (g, v) -> minOf(v, y[g] ?: 0) }
    val total = x.values.sum() + y.values.sum()
    return minOf(0.99, (if (total == 0) 0.0 else 2.0 * inter / total) + bonus)
}

private fun parseMore(more: String): MutableMap<String, String> {
    val o = mutableMapOf<String, String>()
    more.lines().forEach { line ->
        val label = line.substringBefore(":", "").trim()
        val key = EXAMPLE_LABELS[label]
        val text = line.substringAfter(":", "").trim()
        if (key != null && text.isNotBlank()) o[key] = text
    }
    return o
}

internal fun buildItems(vm: DictionaryViewModel, entries: List<Entry>): List<VItem> {
    val out = ArrayList<VItem>()
    vm.phrases.forEach { p ->
        val tr = mutableMapOf("en" to p.en, "my" to p.my)
        p.more.forEach { (label, text) -> EXAMPLE_LABELS[label]?.let { tr[it] = text } }
        out += VItem("Phrase book", p.km, tr.filterValues { it.isNotBlank() }, null, p.audio)
    }
    entries.forEach { e ->
        e.senses.forEach { s ->
            if (s.ex.isNotBlank()) {
                val tr = parseMore(s.exMore)
                if (s.exTr.isNotBlank()) {
                    if (s.exTr.any { it in 'က'..'႟' }) tr.putIfAbsent("my", s.exTr) else tr.putIfAbsent("en", s.exTr)
                }
                out += VItem("Example sentence", s.ex, tr, e)
            }
            val tr = (listOf("en", "my") + OTHER_LANGS.map { it.key }).associateWith { s[it] }.filterValues { it.isNotBlank() }
            if (tr.isNotEmpty()) out += VItem("Dictionary word", e.headword, tr, e, e.audio)
        }
    }
    return out
}

private fun search(items: List<VItem>, from: String, q: String): List<VItem> {
    val nq = norm(q)
    if (nq.isEmpty()) return emptyList()
    // Burmese letters are always searched as Burmese; Latin letters while "I speak" is Burmese as English and Khumi.
    val langs = when {
        q.any { it in '\u1000'..'\u109F' } -> listOf("my")
        from == "my" && q.any { it in 'A'..'Z' || it in 'a'..'z' } -> listOf("en", "km")
        else -> listOf(from)
    }
    val idfs = langs.associateWith { l -> vIdf(items, l) }
    return items.map { it to (langs.flatMap { l ->
            val full = if (l == "km") it.km else (it.tr[l] ?: "")
            (listOf(full) + full.split(Regex("[,;/·()]"))).filter { x -> x.isNotBlank() }.map { x -> vScore(q, x, l, idfs.getValue(l)) }
        }.maxOrNull() ?: 0.0) }
        .filter { it.second >= 0.45 }.sortedByDescending { it.second }.take(5).map { it.first }
}

// Words of a text: Burmese is cut into syllables; English words lose simple endings (eats/eating → eat).
private val MY_SYL = Regex("(?<!\u1039)([\u1000-\u102A\u103F\u104C-\u104F])(?![\u103A\u1039])")
private fun vToks(s: String, l: String): Set<String> {
    var t = norm(s)
    if (l == "my") t = MY_SYL.replace(t.replace(" ", ""), " $1")
    return t.split(" ").filter { it.isNotBlank() }.map { if (l == "en" && it.length > 4) it.replace(Regex("(ing|ed|es|s)$"), "") else it }.toSet()
}
private fun vIdf(items: List<VItem>, l: String): (String) -> Double {
    val df = HashMap<String, Int>(); var n = 0
    items.forEach { val txt = if (l == "km") it.km else it.tr[l]; if (!txt.isNullOrBlank()) { n++; vToks(txt, l).forEach { w -> df[w] = (df[w] ?: 0) + 1 } } }
    return { w -> Math.log(1.0 + (n + 1.0) / (1.0 + (df[w] ?: 0))) }
}
// Important (rare) words count more than small words; a missing key word (like "eat") is a big penalty.
private fun vScore(q: String, cand: String, l: String, idf: (String) -> Double): Double {
    val nq = norm(q); val nc = norm(cand)
    if (nq.isEmpty() || nc.isEmpty()) return 0.0
    if (nq == nc || nq.replace(" ", "") == nc.replace(" ", "")) return 1.0
    val bi = similar(nq, nc)
    if (l == "th" || l == "zh" || l == "ja") return bi
    val qs = vToks(q, l); val cs = vToks(cand, l)
    if (qs.isEmpty() || cs.isEmpty()) return bi
    val wq = qs.sumOf { idf(it) }; val hit = qs.filter { it in cs }.sumOf { idf(it) }; val wc = cs.sumOf { idf(it) }
    val pr = hit / wc; val rc = hit / wq; val f = if (pr + rc > 0) 2 * pr * rc / (pr + rc) else 0.0
    var s = 0.3 * bi + 0.7 * f
    if (qs.maxByOrNull { idf(it) } !in cs) s *= 0.6
    return minOf(0.99, s)
}

/** Voice translator: speak or type, find the Khumi word or sentence, hear it in another language. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceScreen(vm: DictionaryViewModel) {
    val all by vm.allEntries.collectAsStateWithLifecycle()
    val entries = all.orEmpty()
    val items = remember(entries) { buildItems(vm, entries) }
    val speaker = rememberSpeaker()
    val context = LocalContext.current
    var from by rememberSaveable { mutableStateOf("en") }
    var to by rememberSaveable { mutableStateOf("my") }
    var text by rememberSaveable { mutableStateOf("") }
    val results = remember(text, from, items) { search(items, from, text) }
    val canMic = TTS_TAGS[from] != null

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val heard = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (heard.isNotBlank()) {
                text = heard
                val top = search(items, from, heard).firstOrNull()
                val say = top?.tr?.get(to)
                if (say != null && to != "km") speaker.speak(say, to)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Voice translator", fontFamily = Times, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("I speak", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                V_LANGS.forEach { (k, n) -> FilterChip(selected = from == k, onClick = { from = k; text = "" }, label = { Text(n) }) }
            }
            Text("Show and speak in", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                V_LANGS.forEach { (k, n) -> FilterChip(selected = to == k, onClick = { to = k }, label = { Text(n.removeSuffix(" (type)")) }) }
            }
            OutlinedTextField(
                value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text(if (canMic) "Speak or type in ${vName(from)}" else "Type in ${vName(from)}") }, singleLine = true,
            )
            Button(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, TTS_TAGS[from])
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak in ${vName(from)}")
                    }
                    try { launcher.launch(intent) } catch (e: ActivityNotFoundException) {
                        Toast.makeText(context, "This phone has no speech recognition. Install the Google app, or type instead.", Toast.LENGTH_LONG).show()
                    }
                },
                enabled = canMic, modifier = Modifier.fillMaxWidth(),
            ) { Text(if (canMic) "🎤  Speak" else "Speech recognition does not exist for ${vName(from)} yet. Please type.") }

            if (text.isBlank()) {
                Text(
                    "The translator looks up the Khumi Dictionary: its words, example sentences and the ${vm.phrases.size}-sentence phrase book. Try “How are you?” or “Thank you very much”.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (results.isEmpty()) {
                Text("No Khumi translation found for “$text” yet.")
            }
            results.forEach { it ->
                OutlinedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(it.kind.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(it.km, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 26.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            if (it.audio.isNotBlank()) ListenButton("Listen to the Khumi") { speaker.play(it.audio) {} }
                        }
                        val main = it.tr[to]
                        if (to != "km" && main != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${vName(to)}: $main", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                ListenButton("Listen in ${vName(to)}") { speaker.speak(main, to) }
                            }
                        }
                        HorizontalDivider()
                        (listOf("en", "my") + OTHER_LANGS.map { l -> l.key }).filter { k -> k != to && it.tr[k] != null }.forEach { k ->
                            val t = it.tr.getValue(k)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${vName(k)}: $t", modifier = Modifier.weight(1f))
                                if (TTS_TAGS[k] != null) ListenButton("Listen in ${vName(k)}") { speaker.speak(t, k) }
                            }
                        }
                        it.entry?.let { e -> TextButton(onClick = { vm.open(e.id) }) { Text("Open “${e.headword}”") } }
                    }
                }
            }
        }
    }
}
