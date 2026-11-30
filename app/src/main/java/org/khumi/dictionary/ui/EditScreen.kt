package org.khumi.dictionary.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.khumi.dictionary.DictionaryViewModel
import org.khumi.dictionary.data.Entry
import org.khumi.dictionary.data.OTHER_LANGS
import org.khumi.dictionary.data.PARTS_OF_SPEECH
import org.khumi.dictionary.data.POS_BURMESE
import org.khumi.dictionary.data.Sense

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditScreen(vm: DictionaryViewModel, entry: Entry, isNew: Boolean) {
    var headword by rememberSaveable { mutableStateOf(entry.headword) }
    var ipa by rememberSaveable { mutableStateOf(entry.ipa) }
    var variants by rememberSaveable { mutableStateOf(entry.variants) }
    var origin by rememberSaveable { mutableStateOf(entry.origin) }
    var usage by rememberSaveable { mutableStateOf(entry.usage) }
    var related by rememberSaveable { mutableStateOf(entry.related) }
    var senses by remember { mutableStateOf(entry.senses.ifEmpty { listOf(Sense()) }) }

    val valid = headword.isNotBlank() && senses.any { it.en.isNotBlank() || it.my.isNotBlank() }
    val duplicate = headword.isNotBlank() && vm.isDuplicate(headword, entry.id)

    fun updateSense(i: Int, s: Sense) {
        senses = senses.toMutableList().also { it[i] = s }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Add a word" else "Edit “${entry.headword}”") },
                navigationIcon = {
                    IconButton(onClick = { vm.back() }) { Icon(Icons.Filled.Close, contentDescription = "Cancel") }
                },
                actions = {
                    TextButton(
                        enabled = valid,
                        onClick = {
                            vm.save(
                                entry.copy(
                                    headword = headword, ipa = ipa, variants = variants, senses = senses,
                                    origin = origin, usage = usage, related = related,
                                ),
                                isNew,
                            )
                        },
                    ) { Text("Save", fontWeight = FontWeight.Bold) }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Field("Khumi headword · ခူမီး စကားလုံး *", headword) { headword = it }
            if (duplicate) {
                Text(
                    "A word with this spelling already exists. Save it only if it is a different word.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
                )
            }
            Field("Pronunciation (IPA), e.g. kʰu.mi", ipa) { ipa = it }
            Field("Other spellings (comma-separated)", variants) { variants = it }

            senses.forEachIndexed { i, s ->
                SenseCard(
                    index = i,
                    sense = s,
                    canRemove = senses.size > 1,
                    onChange = { updateSense(i, it) },
                    onRemove = { senses = senses.toMutableList().also { list -> list.removeAt(i) } },
                )
            }
            TextButton(onClick = { senses = senses + Sense() }) { Text("+ Add another meaning") }

            Field("Origin · ဇာစ်မြစ် (optional)", origin, singleLine = false) { origin = it }
            Field("Usage note · သုံးစွဲပုံ (optional)", usage, singleLine = false) { usage = it }
            Field("Related Khumi words (comma-separated)", related) { related = it }
            Text(
                "Required: the Khumi headword and at least one meaning in English or Burmese.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
private fun SenseCard(index: Int, sense: Sense, canRemove: Boolean, onChange: (Sense) -> Unit, onRemove: () -> Unit) {
    var showMore by remember(index) { mutableStateOf(OTHER_LANGS.any { sense[it.key].isNotBlank() }) }
    OutlinedCard(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Meaning ${index + 1}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                if (canRemove) TextButton(onClick = onRemove) { Text("Remove") }
            }
            PosPicker(sense.pos) { onChange(sense.with("pos", it)) }
            Field("English meaning", sense.en, singleLine = false) { onChange(sense.with("en", it)) }
            Field("Burmese meaning · မြန်မာ အဓိပ္ပာယ်", sense.my, singleLine = false) { onChange(sense.with("my", it)) }
            Field("Example sentence in Khumi (optional)", sense.ex, singleLine = false) { onChange(sense.with("ex", it)) }
            Field("Example translation (optional)", sense.exTr, singleLine = false) { onChange(sense.with("exTr", it)) }
            TextButton(onClick = { showMore = !showMore }) {
                Text(if (showMore) "Hide other languages" else "Other languages: German, Thai, Japanese, Korean, Chinese, Malay, Hindi, Bengali, Mizo, Lai")
            }
            if (showMore) {
                OTHER_LANGS.forEach { lang ->
                    Field("${lang.english} · ${lang.native}", sense[lang.key]) { onChange(sense.with(lang.key, it)) }
                }
            }
        }
    }
}

@Composable
private fun PosPicker(pos: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) {
            Text(if (pos.isBlank()) "Part of speech · စကားလုံးအမျိုးအစား" else "$pos · ${POS_BURMESE[pos].orEmpty()}")
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("— none —") }, onClick = { onPick(""); open = false })
            PARTS_OF_SPEECH.forEach { (p, my) ->
                DropdownMenuItem(text = { Text("$p · $my") }, onClick = { onPick(p); open = false })
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, singleLine: Boolean = true, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        modifier = Modifier.fillMaxWidth(),
    )
}
