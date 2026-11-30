package org.khumi.dictionary.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Reading Burmese text (Tesseract) and translating whole texts (MyMemory) for the Photo screen. */
object PhotoText {
    private const val TESSDATA = "https://github.com/tesseract-ocr/tessdata_fast/raw/main/"

    fun loadBitmap(context: Context, uri: Uri): Bitmap {
        val src = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val max = maxOf(info.size.width, info.size.height)
            if (max > 2200) { val k = 2200.0 / max; decoder.setTargetSize((info.size.width * k).toInt(), (info.size.height * k).toInt()) }
        }
    }

    private fun download(url: String, to: File) {
        var link = url
        repeat(5) {
            val c = URL(link).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = true
            c.connectTimeout = 20000; c.readTimeout = 60000
            val code = c.responseCode
            if (code in 300..399) { link = c.getHeaderField("Location") ?: throw IllegalStateException("redirect"); c.disconnect(); return@repeat }
            if (code != 200) throw IllegalStateException("HTTP $code")
            val tmp = File(to.path + ".part")
            c.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            if (!tmp.renameTo(to)) throw IllegalStateException("save")
            return
        }
        throw IllegalStateException("too many redirects")
    }

    /** Reads Burmese (and English) text with Tesseract. Downloads the reading data once (a few MB). */
    suspend fun readBurmese(context: Context, bitmap: Bitmap, onStatus: (String) -> Unit): String = withContext(Dispatchers.IO) {
        val base = File(context.filesDir, "tesseract")
        val dir = File(base, "tessdata").apply { mkdirs() }
        for (lang in listOf("mya", "eng")) {
            val f = File(dir, "$lang.traineddata")
            if (!f.exists() || f.length() < 100_000) {
                onStatus("Downloading the Burmese text reader (first time only)…")
                download("$TESSDATA$lang.traineddata", f)
            }
        }
        onStatus("Reading the Burmese text…")
        val api = TessBaseAPI()
        try {
            if (!api.init(base.absolutePath, "mya+eng")) throw IllegalStateException("init")
            api.setImage(bitmap.copy(Bitmap.Config.ARGB_8888, false))
            api.getUTF8Text().orEmpty().replace(Regex("[ \\t]+\\n"), "\n").trim()
        } finally { api.recycle() }
    }

    /** Translates a whole text with the free MyMemory service, a few sentences at a time. */
    suspend fun translate(text: String, to: String): String = withContext(Dispatchers.IO) {
        val from = if (text.any { it in 'က'..'႟' }) "my" else "autodetect"
        if (from == to) return@withContext text
        val target = if (to == "zh") "zh-CN" else to
        val parts = text.replace("\r", "").split(Regex("(?<=[.!?။])\\s+|\\n+")).map { it.trim() }.filter { it.isNotEmpty() }
        val chunks = ArrayList<String>(); var cur = ""
        for (s in parts) { if (cur.isNotEmpty() && (cur.length + 1 + s.length) > 420) { chunks += cur; cur = s } else cur = if (cur.isEmpty()) s else "$cur $s" }
        if (cur.isNotEmpty()) chunks += cur
        chunks.take(20).joinToString(" ") { chunk ->
            val q = URLEncoder.encode(chunk.take(480), "UTF-8")
            val c = URL("https://api.mymemory.translated.net/get?q=$q&langpair=$from|$target").openConnection() as HttpURLConnection
            c.connectTimeout = 20000; c.readTimeout = 30000
            val body = c.inputStream.bufferedReader().use { it.readText() }
            val j = JSONObject(body)
            val t = j.optJSONObject("responseData")?.optString("translatedText").orEmpty()
            if (j.optInt("responseStatus", 200) >= 400 || t.isBlank() || t.contains("MYMEMORY WARNING", true)) throw IllegalStateException("mt")
            t
        }
    }
}
