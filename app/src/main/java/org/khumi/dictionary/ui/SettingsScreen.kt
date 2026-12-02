package org.khumi.dictionary.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.khumi.dictionary.DictionaryViewModel
import java.net.HttpURLConnection
import java.net.URL

private const val RELEASE_API = "https://api.github.com/repos/khumi-dictionary/khumi-dictionary.github.io/releases/tags/latest"
private const val APK_URL = "https://github.com/khumi-dictionary/khumi-dictionary.github.io/releases/latest/download/khumi-dictionary.apk"
private const val WEBSITE = "https://khumi-dictionary.github.io/"

private data class Latest(val code: Long, val name: String)

/** Reads the newest app version from the release notes on GitHub ("versionCode: N", "versionName: x.y.z"). */
private suspend fun fetchLatest(): Latest? = withContext(Dispatchers.IO) {
    runCatching {
        val c = URL(RELEASE_API).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 15000
        c.setRequestProperty("Accept", "application/vnd.github+json")
        val body = c.inputStream.bufferedReader().use { it.readText() }
        val notes = JSONObject(body).optString("body")
        val code = Regex("""versionCode:\s*(\d+)""").find(notes)?.groupValues?.get(1)?.toLong() ?: return@runCatching null
        val name = Regex("""versionName:\s*(\S+)""").find(notes)?.groupValues?.get(1) ?: "?"
        Latest(code, name)
    }.getOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: DictionaryViewModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val info = remember { ctx.packageManager.getPackageInfo(ctx.packageName, 0) }
    val myName = info.versionName ?: "?"
    val myCode = if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()

    var checking by remember { mutableStateOf(false) }
    var latest by remember { mutableStateOf<Latest?>(null) }
    var failed by remember { mutableStateOf(false) }
    fun check() {
        checking = true; failed = false
        scope.launch { latest = fetchLatest(); failed = latest == null; checking = false }
    }
    LaunchedEffect(Unit) { check() }

    var lockOn by remember { mutableStateOf(AppLock.isEnabled(ctx)) }
    val lockProblem = remember { AppLock.problem(ctx) }

    fun openUrl(url: String) = ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Band, titleContentColor = Color.White, navigationIconContentColor = Color.White),
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                title = { Text("Settings · ဆက်တင်များ", fontFamily = Times, fontWeight = FontWeight.Bold) },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // App update
            Section("App update · အပ်ဒိတ်") {
                Text("This phone has version $myName", style = MaterialTheme.typography.bodyLarge)
                when {
                    checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("  Checking for a new version…")
                    }
                    failed -> Text("Could not check. Connect to the internet and try again.", color = MaterialTheme.colorScheme.error)
                    latest != null && latest!!.code > myCode -> {
                        Text("New version ${latest!!.name} is ready.", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Button(onClick = { openUrl(APK_URL) }, modifier = Modifier.fillMaxWidth()) { Text("Download and install") }
                        Text(
                            "The new app downloads, then tap it and choose Install. Your words and settings stay.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    latest != null -> Text("You have the newest version. ✓", color = Color(0xFF2E7D32))
                }
                OutlinedButton(onClick = { check() }, enabled = !checking) { Text("Check for updates") }
            }

            // Fingerprint lock
            Section("Fingerprint lock · လက်ဗွေဖြင့် ဖွင့်ရန်") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (lockOn) "On: the app opens only with your fingerprint, face or phone PIN."
                        else "Off: anyone holding the phone can open the app.",
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = lockOn,
                        enabled = lockOn || lockProblem == null,
                        onCheckedChange = { want ->
                            val activity = ctx as? androidx.fragment.app.FragmentActivity ?: return@Switch
                            AppLock.prompt(activity, if (want) "Switch the lock on" else "Switch the lock off") {
                                lockOn = want
                                AppLock.setEnabled(ctx, want)
                            }
                        },
                    )
                }
                if (!lockOn && lockProblem != null) Text(lockProblem, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            // About
            Section("About · အကြောင်း") {
                Text("An open Khumi dictionary with meanings in 22 languages, Khumi voice recordings, practice sentences and translators.")
                Text(
                    if (vm.isShared) "Shared dictionary: words you add are visible to everyone."
                    else "Offline mode: words you add are saved only on this phone.",
                    color = MaterialTheme.colorScheme.primary,
                )
                Text("Editor and publisher: Khumi Newsbox", style = MaterialTheme.typography.bodySmall)
                Text("Bible stories and their word list: Khumi Baibul Achih (publisher).", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { openUrl(WEBSITE) }) { Text("Open the website") }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}
