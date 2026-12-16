package com.hyperbrowser.app.util

import com.hyperbrowser.app.data.SearchEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Fetches live search suggestions from the selected search engine. */
object SearchSuggestions {
    suspend fun fetch(engine: SearchEngine, rawQuery: String): List<String> = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.isEmpty()) return@withContext emptyList()
        var connection: HttpURLConnection? = null
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = URL(engine.suggestUrl.format(encoded))
            connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) HyperBrowser/1.0")
                setRequestProperty("Accept", "application/json, text/javascript, */*")
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            }
            if (connection.responseCode !in 200..299) return@withContext emptyList()
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parse(text).take(7)
        } catch (_: Exception) {
            emptyList()
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun parse(text: String): List<String> {
        val out = LinkedHashSet<String>()
        try {
            val root = JSONArray(text)
            if (root.length() >= 2) {
                when (val second = root.opt(1)) {
                    is JSONArray -> {
                        for (i in 0 until second.length()) {
                            val item = second.opt(i)
                            when (item) {
                                is String -> if (item.isNotBlank()) out.add(item)
                                is JSONObject -> item.optString("phrase").takeIf { it.isNotBlank() }?.let { out.add(it) }
                                is JSONArray -> {
                                    val phrase = item.optString(0)
                                    if (phrase.isNotBlank()) out.add(phrase)
                                }
                            }
                        }
                    }
                    is JSONObject -> second.optString("phrase").takeIf { it.isNotBlank() }?.let { out.add(it) }
                }
            }
            if (out.isEmpty()) {
                for (i in 0 until root.length()) {
                    val item = root.opt(i)
                    if (item is String && item.isNotBlank()) out.add(item)
                    if (item is JSONObject) item.optString("phrase").takeIf { it.isNotBlank() }?.let { out.add(it) }
                }
            }
        } catch (_: Exception) {
        }
        return out.toList()
    }
}
