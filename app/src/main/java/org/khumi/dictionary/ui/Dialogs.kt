package org.khumi.dictionary.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import org.khumi.dictionary.R
import org.khumi.dictionary.data.Entry

@Composable
fun EntryDetailDialog(entry: Entry, onDismiss: () -> Unit, onEdit: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.khumi, style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Labeled(R.string.burmese, entry.burmese)
                Labeled(R.string.english, entry.english)
                Labeled(R.string.note_label, entry.note)
            }
        },
        confirmButton = { TextButton(onClick = onEdit) { Text(stringResource(R.string.edit)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun Labeled(@StringRes label: Int, value: String) {
    if (value.isBlank()) return
    Column {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun EditEntryDialog(
    entry: Entry,
    isDuplicate: (String) -> Boolean,
    onDismiss: () -> Unit,
    onSave: (Entry) -> Unit,
) {
    var khumi by remember { mutableStateOf(entry.khumi) }
    var burmese by remember { mutableStateOf(entry.burmese) }
    var english by remember { mutableStateOf(entry.english) }
    var note by remember { mutableStateOf(entry.note) }

    val valid = khumi.isNotBlank() && (burmese.isNotBlank() || english.isNotBlank())
    val duplicate = khumi.isNotBlank() && isDuplicate(khumi)

    AlertDialog(
        onDismissRequest = onDismiss,
        // Tapping outside must not throw away what the person typed.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(if (entry.id.isEmpty()) R.string.add_word else R.string.edit_word)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Field(R.string.khumi, khumi) { khumi = it }
                if (duplicate) {
                    Text(
                        stringResource(R.string.duplicate_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Field(R.string.burmese, burmese) { burmese = it }
                Field(R.string.english, english) { english = it }
                Field(R.string.note_label, note, singleLine = false) { note = it }
                Text(stringResource(R.string.required_hint), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onSave(entry.copy(khumi = khumi, burmese = burmese, english = english, note = note)) },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Field(
    @StringRes label: Int,
    value: String,
    singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun AboutDialog(isShared: Boolean, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(if (isShared) R.string.mode_shared else R.string.mode_local),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(stringResource(R.string.publisher), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}
