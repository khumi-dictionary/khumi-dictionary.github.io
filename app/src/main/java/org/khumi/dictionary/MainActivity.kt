package org.khumi.dictionary

import android.os.Bundle
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.khumi.dictionary.ui.AppLock
import org.khumi.dictionary.ui.LockScreen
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
import org.khumi.dictionary.ui.StartScreen
import org.khumi.dictionary.ui.SettingsScreen
import org.khumi.dictionary.ui.PracticeScreen
import org.khumi.dictionary.ui.AlphabetScreen
import org.khumi.dictionary.ui.VoiceScreen
import org.khumi.dictionary.ui.PhotoScreen

class MainActivity : FragmentActivity() {
    /** True while the fingerprint lock is switched on and the app has not been unlocked yet. */
    private var locked by mutableStateOf(false)

    override fun onStop() {
        super.onStop()
        // Lock again whenever the app goes to the background.
        if (AppLock.isEnabled(this) && !isChangingConfigurations && !AppLock.busy) locked = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        locked = AppLock.isEnabled(this)
        enableEdgeToEdge()
        // If the app closed because of an error last time, show that error first, so it can be
        // sent as a screenshot; the app starts after the message is closed.
        val crash = KhumiApp.crashFile(this)
        if (crash.exists()) {
            val text = crash.readText()
            crash.delete()
            android.app.AlertDialog.Builder(this)
                .setTitle("The app closed because of an error")
                .setMessage("Please take a screenshot of this message and send it to the editor.\n\n" + text)
                .setPositiveButton("Copy") { _, _ ->
                    val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Khumi Dictionary error", text))
                    showApp()
                }
                .setNegativeButton("Close") { _, _ -> showApp() }
                .setCancelable(false)
                .show()
        } else {
            showApp()
        }
    }

    private fun showApp() {
        // No screenshots or screen recording of the dictionary (the error message above can still be photographed).
        window.setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE, android.view.WindowManager.LayoutParams.FLAG_SECURE)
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
                BackHandler(enabled = screen !is Screen.Start) { vm.back() }

                if (locked) {
                    LockScreen(onUnlock = { AppLock.prompt(this@MainActivity, "Unlock the Khumi Dictionary") { locked = false } })
                } else when (val s = screen) {
                    is Screen.Start -> StartScreen(vm)
                    is Screen.Home -> HomeScreen(vm)
                    is Screen.Practice -> PracticeScreen(vm)
                    is Screen.Learn -> org.khumi.dictionary.ui.LearnScreen(vm)
                    is Screen.Settings -> SettingsScreen(vm)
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
