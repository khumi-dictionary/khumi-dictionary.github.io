package org.khumi.dictionary.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.khumi.dictionary.DictionaryViewModel
import org.khumi.dictionary.data.OTHER_LANGS
import org.khumi.dictionary.data.POS_BURMESE
import org.khumi.dictionary.data.Search
import org.khumi.dictionary.data.Sense

/** One word, laid out like a printed dictionary entry. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryScreen(vm: DictionaryViewModel, id: String) {
    val all by vm.allEntries.collectAsStateWithLifecycle()
    val entry = all?.firstOrNull { it.id == id }
    val speaker = rememberSpeaker()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Khumi Dictionary", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (entry != null) {
                        IconButton(onClick = { vm.edit(entry) }) { Icon(Icons.Filled.Edit, contentDescription = "Edit this entry") }
                    }
                },
            )
        },
    ) { padding ->
        if (entry == null) {
            Box(
                Modifier
                    .padding(padding)
                    .fillMaxSize(), contentAlignment = Alignment.Center
            ) { Text("This word is no longer in the dictionary.") }
        } else Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                Search.initial(entry),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Text(
                entry.headword,
                fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 38.sp, lineHeight = 44.sp,
                color = MaterialTheme.colorScheme.primary,
            )
            val hasAudio = Regex("^audio/[A-Za-z0-9._-]+$").matches(entry.audio)
            if (entry.ipa.isNotBlank() || hasAudio) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    if (hasAudio) {
                        ListenButton("Listen to the Khumi pronunciation", big = true) {
                            speaker.play(entry.audio) {
                                Toast.makeText(context, "Could not play the recording. Check the internet connection.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    if (entry.ipa.isNotBlank()) {
                        Text("/" + entry.ipa.trim('/') + "/", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            val variants = Search.splitList(entry.variants)
            if (variants.isNotEmpty()) {
                Text(
                    "also spelled " + variants.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Senses grouped by part of speech, numbered when there is more than one.
            entry.senses.groupBy { it.pos }.forEach { (pos, senses) ->
                Spacer(Modifier.height(22.dp))
                if (pos.isNotBlank()) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(pos, fontFamily = Times, fontStyle = FontStyle.Italic, fontSize = 20.sp)
                        POS_BURMESE[pos]?.let {
                            Text("  $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Box(
                        Modifier
                            .padding(top = 2.dp, bottom = 8.dp)
                            .width(64.dp)
                            .height(2.dp)
                            .background(Gold)
                    )
                }
                senses.forEachIndexed { i, s ->
                    SenseBlock(if (senses.size > 1) i + 1 else null, s, speaker)
                }
            }

            if (entry.origin.isNotBlank()) InfoBox("Origin · ဇာစ်မြစ်", entry.origin)
            if (entry.usage.isNotBlank()) InfoBox("Usage · သုံးစွဲပုံ", entry.usage)
            val related = Search.splitList(entry.related)
            if (related.isNotEmpty()) {
                InfoBox("Related words", null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        related.forEach { r ->
                            AssistChip(
                                onClick = { vm.openHeadword(r) },
                                label = { Text(r, fontFamily = Times, color = MaterialTheme.colorScheme.primary) },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(Modifier.padding(top = 28.dp, bottom = 10.dp))
            Text(
                "Edited and published by Khumi Newsbox (#Khuminewsbox)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

/** Language names used in example translations, mapped to speech-voice keys. */
internal val EXAMPLE_LABELS = mapOf(
    "English" to "en", "Burmese" to "my", "German" to "de", "Thai" to "th", "Japanese" to "ja",
    "Korean" to "ko", "Chinese" to "zh", "Malay" to "ms", "Hindi" to "hi", "Bengali" to "bn",
    "Turkish" to "tr", "Vietnamese" to "vi", "Mizo" to "lus", "Lai" to "cnh", "Kayin" to "ksw",
)

@Composable
private fun SenseBlock(number: Int?, s: Sense, speaker: Speaker) {
    Row(Modifier.padding(bottom = 18.dp)) {
        if (number != null) {
            Text(
                "$number",
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.width(26.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            if (s.en.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.en, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
                    if (speaker.canSpeak("en")) ListenButton("Listen in English") { speaker.speak(s.en, "en") }
                }
            }
            if (s.my.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.my, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f, fill = false))
                    if (speaker.canSpeak("my")) ListenButton("Listen in Burmese") { speaker.speak(s.my, "my") }
                }
            }

            val langs = OTHER_LANGS.filter { s[it.key].isNotBlank() }
            if (langs.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                        langs.forEach { lang ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    lang.english,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(84.dp),
                                )
                                // The locale picks the right Japanese or Chinese character shapes.
                                Text(
                                    s[lang.key],
                                    style = MaterialTheme.typography.bodyLarge.merge(TextStyle(localeList = LocaleList(lang.tag))),
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (speaker.canSpeak(lang.key)) {
                                    ListenButton("Listen in ${lang.english}") { speaker.speak(s[lang.key], lang.key) }
                                }
                                if (lang.key == "ksw") {
                                    // Kayin was drafted by Claude; it stays marked until a Kayin speaker checks it.
                                    Text("  draft · to check", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            if (s.ex.isNotBlank()) {
                Row(
                    Modifier
                        .padding(top = 8.dp)
                        .height(IntrinsicSize.Min)
                ) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.outlineVariant)
                    )
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(s.ex, fontFamily = Times, fontStyle = FontStyle.Italic, fontSize = 17.sp)
                        if (s.exTr.isNotBlank()) {
                            val key = if (s.exTr.any { it in '\u1000'..'\u109F' }) "my" else "en"
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    s.exTr,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (speaker.canSpeak(key)) ListenButton("Listen to the translation") { speaker.speak(s.exTr, key) }
                            }
                        }
                        // More translations of the example: one "Language: text" per line.
                        s.exMore.lines().filter { it.isNotBlank() }.forEach { line ->
                            val label = line.substringBefore(":", "").trim()
                            val text = line.substringAfter(":", line).trim()
                            val key = EXAMPLE_LABELS[label]
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (key != null) {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(76.dp),
                                    )
                                }
                                Text(
                                    if (key != null) text else line,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (key != null && speaker.canSpeak(key)) {
                                    ListenButton("Listen in $label") { speaker.speak(text, key) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoBox(title: String, text: String?, content: @Composable () -> Unit = {}) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}
