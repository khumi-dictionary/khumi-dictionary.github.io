package org.khumi.dictionary.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.khumi.dictionary.DictionaryViewModel
import org.khumi.dictionary.R
import java.time.LocalDate

/** The app's Home page, like the website's: map banner, search, word of the day and picture cards. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartScreen(vm: DictionaryViewModel) {
    val all by vm.allEntries.collectAsStateWithLifecycle()
    val words = all.orEmpty().filter { it.headword.isNotBlank() }.sortedBy { it.headword.lowercase() }

    Scaffold(
        floatingActionButton = {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = { vm.newEntry() },
                containerColor = Red, contentColor = androidx.compose.ui.graphics.Color.White,
                icon = { Icon(androidx.compose.material.icons.Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add new vocabulary") },
            )
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Band, titleContentColor = Color.White),
                navigationIcon = { Icon(Icons.Filled.Home, contentDescription = null, tint = Gold, modifier = Modifier.padding(start = 12.dp)) },
                title = { Text("HOME", fontFamily = Times, fontWeight = FontWeight.Bold, letterSpacing = 2.sp) },
                actions = {
                    TextButton(onClick = { vm.learn() }) { Text("LEARN", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    TextButton(onClick = { vm.words() }) { Text("DICTIONARY", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    TextButton(onClick = { vm.practice() }) { Text("PRACTICE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                    androidx.compose.material3.IconButton(onClick = { vm.settings() }) {
                        Icon(androidx.compose.material.icons.Icons.Filled.Settings, contentDescription = "Settings", tint = Color.White)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            // Banner: world map with Paletwa marked, and the title.
            Box(Modifier.fillMaxWidth().height(230.dp).background(Color(0xFF03122F))) {
                Image(
                    painter = painterResource(R.drawable.map_banner),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Text(
                    "Khumi Dictionary",
                    modifier = Modifier.align(Alignment.Center).offset(y = (-24).dp).padding(horizontal = 12.dp),
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        fontFamily = Times, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 46.sp,
                        brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFFFF3C4), Color(0xFFE9B94F))),
                        shadow = Shadow(Color(0xCC000000), Offset(0f, 6f), 14f),
                    ),
                )
            }

            // Search: opens the word list.
            Surface(
                onClick = { vm.words() },
                shape = RoundedCornerShape(14.dp),
                shadowElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(horizontal = 16.dp).offset(y = (-26).dp).fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.size(12.dp))
                    Text("Search in any of the 22 languages", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                }
            }

            Column(Modifier.padding(horizontal = 16.dp).offset(y = (-10).dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(
                    "${words.size} words · ${vm.phrases.size} practice sentences · 22 languages",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Word of the day.
                if (words.isNotEmpty()) {
                    val w = words[(LocalDate.now().toEpochDay() % words.size).toInt()]
                    val s = w.senses.firstOrNull()
                    Card(
                        onClick = { vm.open(w.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row {
                            Box(Modifier.size(width = 5.dp, height = 110.dp).background(MaterialTheme.colorScheme.primary))
                            Column(Modifier.padding(16.dp)) {
                                Text("WORD OF THE DAY", style = MaterialTheme.typography.labelMedium, letterSpacing = 1.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(w.headword, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                if (s != null) Text(listOf(s.en, s.my).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }

                PictureCard(R.drawable.pic_learn, "Learn", "သင်ယူရန်", "Short lessons step by step, with hearts, XP and a daily streak.") { vm.learn() }
                PictureCard(R.drawable.pic_words, "Dictionary", "အဘိဓာန်", "Look up and browse all Khumi words in 22 languages.") { vm.words() }
                PictureCard(R.drawable.pic_practice, "Practice", "လေ့ကျင့်ရန်", "Everyday sentences with real Khumi voice, and a word quiz.") { vm.practice() }
                PictureCard(R.drawable.pic_alphabet, "Alphabet", "အက္ခရာ", "The Khumi letters with their Burmese names.") { vm.alphabet() }
                PictureCard(R.drawable.pic_voice, "Voice translator", "အသံဖြင့် ဘာသာပြန်", "Speak or type in any language and find the Khumi.") { vm.voice() }
                PictureCard(R.drawable.pic_photo, "Photo & QR", "ဓာတ်ပုံဖြင့် ဘာသာပြန်", "Read and translate the text in a photo; share with QR codes.") { vm.photo() }

                Text(
                    "Editor and publisher: Khumi Newsbox",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 24.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PictureCard(@DrawableRes pic: Int, title: String, my: String, text: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        LivePicture(pic, Modifier.fillMaxWidth().aspectRatio(400f / 220f).clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)))
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(my, style = MaterialTheme.typography.bodyLarge)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Plays an animated WebP picture (the same small movements as on the website); still picture on Android 8. */
@Composable
private fun LivePicture(@DrawableRes pic: Int, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            android.widget.ImageView(ctx).apply {
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                if (android.os.Build.VERSION.SDK_INT >= 28 && !org.khumi.dictionary.KhumiApp.safeMode) {
                    val d = android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(ctx.resources, pic))
                    setImageDrawable(d)
                    (d as? android.graphics.drawable.AnimatedImageDrawable)?.start()
                } else {
                    setImageResource(pic)
                }
            }
        },
    )
}
