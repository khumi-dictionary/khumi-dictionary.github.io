package org.khumi.dictionary.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.khumi.dictionary.DictionaryViewModel
import org.khumi.dictionary.data.Entry
import org.khumi.dictionary.data.Search

/** Khumi alphabet with the Burmese letter names (chart by Khumi Online Sermon). */
val KHUMI_ALPHABET = listOf(
    "A" to "အာ", "Y" to "အဲယ်", "YH" to "အိစ်", "AW" to "ဪ", "B" to "ဘီ", "CH" to "ဇော်", "D" to "ဒီ",
    "E" to "အယ်", "F" to "အဲစ်ဖ်", "H" to "အိန်း", "I" to "အီး", "J" to "ယက်", "K" to "ကယ်", "L" to "အယ်လ်",
    "M" to "အမ့်", "N" to "အင်", "NG" to "အိန်", "O" to "အို", "P" to "ပီ", "R" to "အာရ်", "S" to "အက်စ်",
    "T" to "သီ", "U" to "ဦ", "V" to "ဗီ", "Z" to "ယင့် (ဇ)",
)

private fun wordsFor(letter: String, entries: List<Entry>): List<Entry> {
    val l = letter.lowercase()
    val longer = KHUMI_ALPHABET.map { it.first.lowercase() }.filter { it.length > l.length && it.startsWith(l) }
    return entries.filter { e ->
        val k = Search.fold(e.headword)
        k.startsWith(l) && longer.none { k.startsWith(it) }
    }.sortedBy { Search.fold(it.headword) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlphabetScreen(vm: DictionaryViewModel) {
    val all by vm.allEntries.collectAsStateWithLifecycle()
    val entries = all.orEmpty()
    val speaker = rememberSpeaker()
    var selected by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Khumi Alphabet · ခူမီး အက္ခရာ", fontFamily = Times, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(96.dp),
            modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "${KHUMI_ALPHABET.size} letters · tap a letter to hear its Burmese name and see words that start with it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(KHUMI_ALPHABET) { (letter, my) ->
                val on = selected == letter
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth().clickable {
                        selected = if (on) "" else letter
                        if (!on) speaker.speak(my, "my")
                    },
                    border = BorderStroke(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(letter, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = MaterialTheme.colorScheme.primary)
                        Text(if (letter.length == 1) letter.lowercase() else letter.first() + letter.drop(1).lowercase(), fontFamily = Times, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(my, fontSize = 18.sp, textAlign = TextAlign.Center)
                    }
                }
            }
            if (selected.isNotEmpty()) {
                val my = KHUMI_ALPHABET.firstOrNull { it.first == selected }?.second.orEmpty()
                val words = wordsFor(selected, entries)
                item(span = { GridItemSpan(maxLineSpan) }) {
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("$selected · $my", fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.weight(1f))
                                ListenButton("Listen to the Burmese name") { speaker.speak(my, "my") }
                            }
                            if (words.isEmpty()) Text("No words with this letter yet.")
                            words.forEach { e ->
                                val s = e.senses.firstOrNull()
                                val g = listOfNotNull(s?.en, s?.my).filter { it.isNotBlank() }.joinToString(" · ")
                                TextButton(onClick = { vm.open(e.id) }) {
                                    Text(if (g.isBlank()) e.headword else "${e.headword} · $g", modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Letter names in Burmese: chart by Khumi Online Sermon (ခူမီးစာ ဗျည်းနှင့် မြန်မာအသံထွက်).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        }
    }
}
