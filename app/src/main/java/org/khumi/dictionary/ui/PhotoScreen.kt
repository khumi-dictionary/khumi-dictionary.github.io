package org.khumi.dictionary.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import org.khumi.dictionary.DictionaryViewModel
import org.khumi.dictionary.R
import org.khumi.dictionary.data.OTHER_LANGS

private data class PLine(val line: String, val top: List<VItem>)

private fun match(items: List<VItem>, text: String): List<PLine> =
    text.split(Regex("\\n|(?<=[.?!။])\\s+")).map { it.trim() }.filter { norm(it).length > 1 }.take(30).map { line ->
        val nq = norm(line)
        val burmese = line.any { it in 'က'..'႟' }
        val top = items.map {
            val score = if (burmese) (it.tr["my"] ?: "").split(Regex("[,;/·()]")).maxOf { x -> similar(nq, norm(x)) }
            else maxOf(similar(nq, norm(it.km)), (it.tr["en"] ?: "").split(Regex("[,;/·()]")).maxOf { x -> similar(nq, norm(x)) })
            it to score
        }.filter { it.second >= 0.45 }.sortedByDescending { it.second }.distinctBy { it.first.km + it.first.kind }.take(2).map { it.first }
        PLine(line, top)
    }

private val TRANSLATE_TO = listOf("my" to "Burmese", "en" to "English", "de" to "German", "th" to "Thai", "ja" to "Japanese",
    "ko" to "Korean", "zh" to "Chinese", "ms" to "Malay", "hi" to "Hindi", "bn" to "Bengali", "tr" to "Turkish", "vi" to "Vietnamese", "no" to "Norwegian", "es" to "Spanish", "ar" to "Arabic", "fr" to "French", "ru" to "Russian", "ur" to "Urdu")

/** Photo translation (Latin text on the device, Burmese with Tesseract), whole-text translation, and QR codes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoScreen(vm: DictionaryViewModel) {
    val all by vm.allEntries.collectAsStateWithLifecycle()
    val entries = all.orEmpty()
    val items = remember(entries) { buildItems(vm, entries) }
    val speaker = rememberSpeaker()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var burmese by rememberSaveable { mutableStateOf(false) }
    var to by rememberSaveable { mutableStateOf("my") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var lines by remember { mutableStateOf<List<PLine>?>(null) }
    var full by remember { mutableStateOf<String?>(null) }
    var fullBusy by remember { mutableStateOf(false) }

    fun translateAll() {
        val src = text.trim(); if (src.isEmpty()) return
        val target = to
        fullBusy = true; full = null
        scope.launch {
            full = try { PhotoText.translate(src, target) } catch (e: Exception) { msg = "Automatic translation failed. Check the internet connection and try again."; null }
            fullBusy = false
        }
    }
    fun done(result: String) {
        text = result.trim()
        lines = match(items, text)
        msg = if (text.isBlank()) "No text found. Try a clearer, closer photo with good light." else ""
        busy = false
        if (text.isNotBlank()) {
            if (to == "my" && text.any { it in 'က'..'႟' }) to = "en"
            translateAll()
        }
    }
    fun read(bmp: Bitmap) {
        busy = true; full = null; lines = null
        if (burmese) {
            scope.launch {
                try { done(PhotoText.readBurmese(context, bmp) { s -> msg = s }) }
                catch (e: Exception) { busy = false; msg = "Could not read the Burmese text. The first time, the phone needs internet to download the reader." }
            }
        } else {
            msg = "Reading the text in your photo…"
            scope.launch {
                try {
                    // The photo may be sideways or upside down: read it in all four directions and keep the best result.
                    val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    var best = ""
                    for (deg in listOf(0, 90, 270, 180)) {
                        val r = client.process(InputImage.fromBitmap(bmp, deg)).await().text
                        if (r.count { it.isLetter() } > best.count { it.isLetter() }) best = r
                    }
                    done(best)
                } catch (e: Exception) { busy = false; msg = "Could not read the photo. You can type the text below." }
            }
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) { photo = bmp; read(bmp) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            try { val bmp = PhotoText.loadBitmap(context, uri); photo = bmp; read(bmp) }
            catch (e: Exception) { msg = "Could not open this photo." }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Photo & QR", fontFamily = Times, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("📷 Photo translation", fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text("Take a photo of text in Khumi, English, Burmese, German or another language and see what it means.", style = MaterialTheme.typography.bodySmall)
            Text("Text in the photo", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = !burmese, onClick = { burmese = false }, label = { Text("Latin letters (Khumi, English, German…)") })
                FilterChip(selected = burmese, onClick = { burmese = true; if (to == "my") to = "en" }, label = { Text("Burmese · မြန်မာ") })
            }
            Text("Translate to", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TRANSLATE_TO.forEach { (k, n) -> FilterChip(selected = to == k, onClick = { to = k; full = null; if (text.isNotBlank()) translateAll() }, label = { Text(n) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(enabled = !busy, onClick = { try { camera.launch(null) } catch (e: Exception) { msg = "No camera app found." } }) { Text("📷 Take photo") }
                OutlinedButton(enabled = !busy, onClick = { gallery.launch("image/*") }) { Text("🖼 Choose photo") }
            }
            photo?.let { Image(it.asImageBitmap(), contentDescription = "Your photo", modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) }
            if (busy) CircularProgressIndicator()
            if (msg.isNotBlank()) Text(msg, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth(),
                label = { Text("Text from the photo (you can correct it or type)") }, minLines = 3,
            )
            Button(onClick = { lines = match(items, text); translateAll() }) { Text("Translate this text") }
            if (fullBusy || full != null) {
                OutlinedCard(Modifier.fillMaxWidth(), border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val name = TRANSLATE_TO.firstOrNull { it.first == to }?.second ?: to
                        Text("$name translation", fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        if (fullBusy) Text("Translating…")
                        full?.let { tr ->
                            Text(tr, fontSize = 18.sp, lineHeight = 28.sp)
                            if (TTS_TAGS[to] != null) ListenButton("Listen in $name") { speaker.speak(tr, to) }
                            Text("Machine translation. Please check important text.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            lines?.let { ls -> if (ls.isNotEmpty() && ls.none { it.top.isNotEmpty() }) Text("These sentences are not in the Khumi Dictionary yet, so there is no Khumi translation for them.", style = MaterialTheme.typography.bodySmall) }
            lines?.filter { it.top.isNotEmpty() }?.forEach { pl ->
                Text("“${pl.line}”", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                pl.top.forEach { it ->
                    OutlinedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(it.km, fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 22.sp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            if (it.audio.isNotBlank()) ListenButton("Listen to the Khumi") { speaker.play(it.audio) {} }
                        }
                            HorizontalDivider()
                            (listOf("en", "my") + OTHER_LANGS.map { l -> l.key }).filter { k -> it.tr[k] != null }.forEach { k ->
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

            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text("QR codes · share the dictionary", fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text("Let someone scan these with their phone camera.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.qr_web), contentDescription = "QR code for the website", modifier = Modifier.size(150.dp))
                    Text("Website", fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.qr_apk), contentDescription = "QR code for the Android app", modifier = Modifier.size(150.dp))
                    Text("Android app", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
