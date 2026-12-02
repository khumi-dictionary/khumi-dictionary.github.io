package org.khumi.dictionary.data

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Anonymous user count: once a day the app adds one record (random device number, day,
 * "app Android", phone language) to the dictionary's Firebase database. No names, no accounts.
 * Only the editor can read these records (Statistics on the website).
 */
object VisitCounter {
    private const val API_KEY = "AIzaSyCo04J6OpG5Xo7SRTchsIYG3GZdbSLY7UM"
    private const val BASE = "https://firestore.googleapis.com/v1/projects/khumi-dictionary/databases/(default)/documents/visits"

    fun log(context: Context) {
        try {
            val prefs = context.getSharedPreferences("visit", Context.MODE_PRIVATE)
            val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            if (prefs.getString("day", "") == day) return
            val dev = prefs.getString("dev", null) ?: UUID.randomUUID().toString().replace("-", "").take(20).also {
                prefs.edit().putString("dev", it).apply()
            }
            val lang = Locale.getDefault().toLanguageTag().take(10).replace("\"", "")
            val body = """{"fields":{"day":{"stringValue":"$day"},"dev":{"stringValue":"$dev"},""" +
                """"plat":{"stringValue":"app Android"},"lang":{"stringValue":"$lang"},""" +
                """"at":{"integerValue":"${System.currentTimeMillis()}"}}}"""
            val conn = URL("$BASE?documentId=${day}_$dev&key=$API_KEY").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            conn.disconnect()
            // 200 = counted; 409 = already counted today (from before a reinstall). Otherwise try again next start.
            if (code == 200 || code == 409) prefs.edit().putString("day", day).apply()
        } catch (_: Exception) {
            // Offline: try again next time the app starts.
        }
    }
}
