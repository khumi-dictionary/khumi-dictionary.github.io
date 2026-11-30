package org.khumi.dictionary

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.khumi.dictionary.ui.DictionaryTheme
import org.khumi.dictionary.ui.EditScreen
import org.khumi.dictionary.ui.EntryScreen
import org.khumi.dictionary.ui.HomeScreen
import org.khumi.dictionary.ui.PracticeScreen
import org.khumi.dictionary.ui.AlphabetScreen
import org.khumi.dictionary.ui.VoiceScreen
import org.khumi.dictionary.ui.PhotoScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DictionaryTheme {
                val vm: DictionaryViewModel = viewModel()
                val screen by vm.screen.collectAsStateWithLifecycle()
                val message by vm.message.collectAsStateWithLifecycle()
                val context = LocalContext.current

                LaunchedEffect(message) {
                    val text = message ?: return@LaunchedEffect
                    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                    vm.clearMessage()
                }
                BackHandler(enabled = screen !is Screen.Home) { vm.back() }

                when (val s = screen) {
                    is Screen.Home -> HomeScreen(vm)
                    is Screen.Practice -> PracticeScreen(vm)
                    is Screen.Alphabet -> AlphabetScreen(vm)
                    is Screen.Voice -> VoiceScreen(vm)
                    is Screen.Photo -> PhotoScreen(vm)
                    is Screen.Detail -> EntryScreen(vm, s.id)
                    is Screen.Edit -> EditScreen(vm, s.entry, s.isNew)
                }
            }
        }
    }
}
