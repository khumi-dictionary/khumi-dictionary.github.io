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
import androidx.compose.material.icons.filled.Info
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
                title = {
                    Column {
                        Text("Khumi Dictionary", fontFamily = Times, fontWeight = FontWeight.Bold)
                        Text(
                            "ခူမီး အဘိဓာန် · ${all?.size ?: 0} words",
                            style = MaterialTheme.typography.labelMedium, color = Gold,
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { vm.practice() }) { Text("Practice", color = Gold, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { vm.alphabet() }) { Text("ABC", color = Gold, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { vm.voice() }) { Text("🎤", color = Gold, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { vm.photo() }) { Text("📷", color = Gold, fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { showLock = true }) { Text(if (lockOn) "🔒" else "🔓", color = Gold, fontWeight = FontWeight.Bold) }
                    IconButton(onClick = { showAbout = true }) { Icon(Icons.Filled.Info, contentDescription = "About") }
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
                placeholder = { Text("Search in any of the 16 languages") },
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
                    Text("Edited and published by Khumi Newsbox (#Khuminewsbox)", style = MaterialTheme.typography.bodySmall)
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
