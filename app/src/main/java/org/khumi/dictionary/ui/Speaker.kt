package org.khumi.dictionary.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import org.khumi.dictionary.R
import java.util.Locale

/** Where Khumi pronunciation recordings are published (the dictionary website). */
const val AUDIO_BASE = "https://khumi-dictionary.github.io/"

/** Language codes used by the phone's text-to-speech voices. */
val TTS_TAGS = mapOf(
    "en" to "en-US", "my" to "my-MM", "de" to "de-DE", "th" to "th-TH",
    "ja" to "ja-JP", "ko" to "ko-KR", "zh" to "zh-CN",
    "ms" to "ms-MY", "hi" to "hi-IN", "bn" to "bn-IN",
    "tr" to "tr-TR", "vi" to "vi-VN", "no" to "nb-NO", "es" to "es-ES", "ar" to "ar-SA", "fr" to "fr-FR", "ru" to "ru-RU", "ur" to "ur-PK",
    // No text-to-speech voice exists for Mizo, Lai, Kayin or Khumi.
)

/**
 * Reads meanings aloud with the phone's own voices, and plays Khumi recordings.
 * Khumi has no text-to-speech voice, so Khumi words are only ever played from
 * real recordings.
 */
class Speaker(context: Context) : TextToSpeech.OnInitListener {
    private val tts = TextToSpeech(context.applicationContext, this)
    private var player: MediaPlayer? = null
    var ready by mutableStateOf(false)
        private set

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
    }

    /** True if this phone has a voice for the language (e.g. "de"). */
    fun canSpeak(key: String): Boolean {
        if (!ready) return false
        val tag = TTS_TAGS[key] ?: return false
        return try {
            tts.isLanguageAvailable(Locale.forLanguageTag(tag)) >= TextToSpeech.LANG_AVAILABLE
        } catch (e: Exception) {
            false
        }
    }

    fun speak(text: String, key: String) {
        val tag = TTS_TAGS[key] ?: return
        player?.stop()
        tts.language = Locale.forLanguageTag(tag)
        tts.setSpeechRate(0.9f)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "say")
    }

    /** Plays a Khumi recording from the website, e.g. "audio/day-monday.mp3". */
    fun play(path: String, onError: () -> Unit) {
        tts.stop()
        player?.release()
        player = MediaPlayer().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            setOnPreparedListener { it.start() }
            setOnErrorListener { _, _, _ -> onError(); true }
            try {
                setDataSource(AUDIO_BASE + path)
                prepareAsync()
            } catch (e: Exception) {
                onError()
            }
        }
    }

    fun shutdown() {
        tts.shutdown()
        player?.release()
        player = null
    }
}

@Composable
fun rememberSpeaker(): Speaker {
    val context = LocalContext.current
    val speaker = remember { Speaker(context) }
    DisposableEffect(speaker) { onDispose { speaker.shutdown() } }
    return speaker
}

@Composable
fun ListenButton(description: String, big: Boolean = false, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(if (big) 48.dp else 36.dp)) {
        Icon(
            painterResource(R.drawable.ic_volume),
            contentDescription = description,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(if (big) 26.dp else 20.dp),
        )
    }
}
