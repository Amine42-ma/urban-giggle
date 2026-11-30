package com.basira.assistant

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Voice search through the free Wikipedia API (Arabic or French edition). No key, no account. */
object WikiSearch {
    /** A short answer, or null if nothing was found. Throws IOException when offline. Call off the main thread. */
    fun answer(lang: String, query: String): String? {
        val url = "https://" + lang + ".wikipedia.org/w/api.php?action=query&format=json&utf8=1" +
            "&generator=search&gsrlimit=1&gsrsearch=" + URLEncoder.encode(query, "UTF-8") +
            "&prop=extracts&exintro=1&explaintext=1&exsentences=3&redirects=1"
        val body = get(url)
        val pages = JSONObject(body).optJSONObject("query")?.optJSONObject("pages") ?: return null
        val keys = pages.keys()
        if (!keys.hasNext()) return null
        val page = pages.getJSONObject(keys.next())
        val text = clean(page.optString("extract"))
        return if (text.isEmpty()) null else text
    }

    /** Removes brackets (pronunciations, references) that sound terrible when read aloud, and shortens. */
    private fun clean(raw: String): String {
        var t = raw.replace(Regex("\\([^)]*\\)"), " ")
        t = t.replace(Regex("\\[[^\\]]*\\]"), " ")
        t = t.replace(Regex("\\s+"), " ").trim()
        if (t.length > 600) {
            val cut = t.lastIndexOf('.', 600)
            t = if (cut > 200) t.substring(0, cut + 1) else t.take(600)
        }
        return t
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10000
            c.readTimeout = 15000
            c.setRequestProperty("User-Agent", "Basira/2.0 (Android accessibility app)")
            if (c.responseCode !in 200..299) throw IOException("HTTP " + c.responseCode)
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
