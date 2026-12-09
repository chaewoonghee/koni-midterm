package com.koni.adapters

import android.content.Context
import android.util.Base64
import com.koni.core.*
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject

class HttpsCommunityReviews(context: Context, private val baseUrl: String, private val io: CoroutineDispatcher) : CommunityReviewsPort {
    private val preferences = context.applicationContext.getSharedPreferences("community_identity", Context.MODE_PRIVATE)
    override val configured: Boolean get() = baseUrl.startsWith("https://", ignoreCase = true)
    @Synchronized private fun token(): String {
        preferences.getString("installation_secret", null)?.let { return it }
        val secret = Base64.encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) }, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        if (!preferences.edit().putString("installation_secret", secret).commit()) throw CommunityFailure("identity")
        return secret
    }
    private fun request(method: String, path: String, body: JSONObject? = null): JSONObject {
        if (!configured) throw CommunityFailure("not_configured")
        val connection = URL(baseUrl.trimEnd('/') + "/api/community/" + path).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.requestMethod = method
            connection.connectTimeout = 8_000
            connection.readTimeout = 12_000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Authorization", "Bearer " + token())
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            if (status == 204) return JSONObject()
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (status !in 200..299) throw CommunityFailure(json?.optString("code")?.takeIf { it.isNotBlank() } ?: "unavailable")
            return json ?: throw CommunityFailure("unavailable")
        } catch (e: CommunityFailure) { throw e }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { throw CommunityFailure("offline") }
        finally { connection.disconnect() }
    }
    private fun review(json: JSONObject) = SharedReview(json.getString("id"), json.getString("author"), json.getString("text"),
        json.getInt("rating"), json.getString("language"), json.getLong("updatedAt"), json.getBoolean("mine"))
    override suspend fun list(subject: ReviewSubject, cursor: String?): SharedReviewPage = withContext(io) {
        fun encode(value: String) = URLEncoder.encode(value, "UTF-8")
        val json = request("GET", "reviews?kind=${encode(subject.kind)}&subject=${encode(subject.id)}" + (cursor?.let { "&cursor=${encode(it)}" } ?: ""))
        val rows = json.getJSONArray("reviews")
        SharedReviewPage(List(rows.length()) { review(rows.getJSONObject(it)) }, json.optJSONObject("mine")?.let(::review),
            json.optString("cursor").takeUnless { it.isBlank() || it == "null" })
    }
    override suspend fun publish(subject: ReviewSubject, text: String, rating: Int, language: AppLanguage): SharedReview = withContext(io) {
        require(text.trim().length in 5..500 && rating in 1..5)
        val target = JSONObject().put("kind", subject.kind).put("id", subject.id).put("title", subject.title).put("address", subject.address)
        review(request("PUT", "reviews", JSONObject().put("subject", target).put("text", text.trim()).put("rating", rating).put("language", language.code)).getJSONObject("review"))
    }
    override suspend fun remove(id: String) { withContext(io) { request("DELETE", "reviews/$id") } }
    override suspend fun report(id: String) { withContext(io) { request("POST", "reviews/$id/report", JSONObject().put("reason", "other")) } }
}
