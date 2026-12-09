package com.koni.adapters

import com.koni.core.AppLanguage
import com.koni.core.TranslationPort
import com.koni.core.TranslationRequest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Sends only the explicitly confirmed text over HTTPS; image data is never part of this port. */
class MyMemoryTranslationAdapter(
    private val io: CoroutineDispatcher,
    private val endpoint: String = "https://api.mymemory.translated.net/get",
    private val request: (String) -> Pair<Int, String> = ::get,
) : TranslationPort {
    override suspend fun translate(request: TranslationRequest): String? = withContext(io) {
        val target = when (request.target) {
            AppLanguage.KO -> "en" // Korean UI uses English fallback for recognized sign meanings.
            AppLanguage.EN -> "en"
            AppLanguage.JA -> "ja"
            AppLanguage.ZH_CN -> "zh-CN"
            AppLanguage.ZH_TW -> "zh-TW"
            AppLanguage.VI -> "vi"
        }
        val query = "q=${encode(request.confirmedText)}&langpair=ko%7C$target"
        val (status, body) = this@MyMemoryTranslationAdapter.request("$endpoint?$query")
        if (status == 429 || status !in 200..299) return@withContext null
        runCatching {
            val root = JSONObject(body)
            if (root.optInt("responseStatus", status) != 200) return@runCatching null
            root.optJSONObject("responseData")?.optString("translatedText")
                ?.takeIf { it.isNotBlank() && it != "null" }
        }.getOrNull()
    }

    private fun encode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    private companion object {
        fun get(url: String): Pair<Int, String> {
            val connection = URL(url).openConnection() as HttpURLConnection
            return try {
                connection.requestMethod = "GET"
                connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
                connection.readTimeout = READ_TIMEOUT_MILLIS
                connection.setRequestProperty("Accept", "application/json")
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
                status to body
            } finally { connection.disconnect() }
        }

        const val CONNECT_TIMEOUT_MILLIS = 10_000
        const val READ_TIMEOUT_MILLIS = 10_000
    }
}
