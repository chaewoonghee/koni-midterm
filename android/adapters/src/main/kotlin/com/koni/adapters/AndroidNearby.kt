package com.koni.adapters

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.koni.core.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AndroidCurrentLocation(context: Context) : CurrentLocationPort {
    private val app = context.applicationContext
    private val manager = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    override suspend fun current(): GeoPoint {
        val fine = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) throw NearbyFailure(NearbyFailureCode.PERMISSION_DENIED)
        val enabled = try { manager.getProviders(true).filter { it == LocationManager.GPS_PROVIDER || it == LocationManager.NETWORK_PROVIDER } }
            catch (e: SecurityException) { throw NearbyFailure(NearbyFailureCode.PERMISSION_DENIED, e) }
        if (enabled.isEmpty()) throw NearbyFailure(NearbyFailureCode.LOCATION_DISABLED)
        val providers = enabled.filter { fine || it != LocationManager.GPS_PROVIDER }
        if (providers.isEmpty()) throw NearbyFailure(NearbyFailureCode.LOCATION_DISABLED)
        val location = try {
            requestCurrentFromProviders(providers) { provider ->
                val candidate = if (Build.VERSION.SDK_INT >= 30) currentModern(provider) else currentLegacy(provider)
                if (!candidate.latitude.isFinite() || !candidate.longitude.isFinite() || !candidate.accuracy.isFinite() ||
                    kotlin.math.abs(candidate.latitude) > 90 || kotlin.math.abs(candidate.longitude) > 180 || candidate.accuracy < 0)
                    throw IllegalStateException("Invalid location")
                candidate
            }
        } catch (e: TimeoutCancellationException) {
            throw NearbyFailure(NearbyFailureCode.LOCATION_TIMEOUT, e)
        } catch (e: SecurityException) {
            throw NearbyFailure(NearbyFailureCode.PERMISSION_DENIED, e)
        } catch (e: CancellationException) { throw e
        } catch (e: Exception) { throw NearbyFailure(NearbyFailureCode.LOCATION_UNAVAILABLE, e) }
        if (!location.latitude.isFinite() || !location.longitude.isFinite() || !location.accuracy.isFinite() ||
            kotlin.math.abs(location.latitude) > 90 || kotlin.math.abs(location.longitude) > 180)
            throw NearbyFailure(NearbyFailureCode.LOCATION_UNAVAILABLE)
        return GeoPoint(location.latitude, location.longitude, location.accuracy.toDouble(), location.time)
    }

    @androidx.annotation.RequiresApi(30)
    private suspend fun currentModern(provider: String): Location = withTimeout(12_000) {
        suspendCancellableCoroutine { continuation ->
            val cancellation = android.os.CancellationSignal()
            continuation.invokeOnCancellation { cancellation.cancel() }
            manager.getCurrentLocation(provider, cancellation, app.mainExecutor) { location ->
                if (!continuation.isActive) return@getCurrentLocation
                if (location == null) continuation.resumeWithException(IllegalStateException("No location"))
                else continuation.resume(location)
            }
        }
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    private suspend fun currentLegacy(provider: String): Location = withTimeout(12_000) {
        suspendCancellableCoroutine { continuation ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { manager.removeUpdates(this) }
                    if (continuation.isActive) continuation.resume(location)
                }
                @Deprecated("Deprecated in Android") override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
                @Deprecated("Deprecated in Android") override fun onProviderEnabled(provider: String) = Unit
                @Deprecated("Deprecated in Android") override fun onProviderDisabled(provider: String) { if (continuation.isActive) continuation.resumeWithException(IllegalStateException("Provider disabled")) }
            }
            continuation.invokeOnCancellation { runCatching { manager.removeUpdates(listener) } }
            manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
        }
    }
}

/** Calls the same server-side Kakao proxy as the web prototype. The service URL must be explicitly configured. */
class HttpsNearbySearchAdapter(
    private val baseUrl: String,
    private val io: CoroutineDispatcher,
) : NearbySearchPort {
    override suspend fun search(location: GeoPoint, profile: NearbyPlaceProfile): List<NearbyPlace> = suspendCancellableCoroutine { continuation ->
        val activeConnection = AtomicReference<HttpURLConnection?>()
        continuation.invokeOnCancellation { activeConnection.get()?.disconnect() }
        io.dispatch(continuation.context, Runnable {
            if (!continuation.isActive) return@Runnable
            try { continuation.resume(request(location, profile, activeConnection, continuation)) }
            catch (e: CancellationException) { if (continuation.isActive) continuation.resumeWithException(e) }
            catch (e: Exception) { if (continuation.isActive) continuation.resumeWithException(e) }
        })
    }

    private fun request(location: GeoPoint, profile: NearbyPlaceProfile, active: AtomicReference<HttpURLConnection?>,
        continuation: kotlinx.coroutines.CancellableContinuation<List<NearbyPlace>>): List<NearbyPlace> {
        if (baseUrl.isBlank()) throw NearbyFailure(NearbyFailureCode.NOT_CONFIGURED)
        if (!baseUrl.startsWith("https://", ignoreCase = true)) throw NearbyFailure(NearbyFailureCode.INVALID_REQUEST)
        val query = listOf("lat" to location.latitude.toString(), "lng" to location.longitude.toString(), "query" to profile.query, "category" to profile.categoryCode)
            .joinToString("&") { (key, value) -> "$key=${URLEncoder.encode(value, Charsets.UTF_8.name())}" }
        val endpoint = baseUrl.trimEnd('/') + "/api/nearby?$query"
        var connection: HttpURLConnection? = null
        try {
            connection = URL(endpoint).openConnection() as HttpURLConnection
            active.set(connection)
            if (!continuation.isActive) { connection.disconnect(); throw CancellationException("Search cancelled") }
            connection.requestMethod = "GET"
            connection.connectTimeout = 8_000
            connection.readTimeout = 14_000
            connection.setRequestProperty("Accept", "application/json")
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull()
            if (status !in 200..299) {
                val code = json?.optString("code").orEmpty()
                throw NearbyFailure(when {
                    status == 429 || code == "provider_limit" -> NearbyFailureCode.RATE_LIMITED
                    code == "provider_not_configured" -> NearbyFailureCode.NOT_CONFIGURED
                    status == 400 -> NearbyFailureCode.INVALID_REQUEST
                    else -> NearbyFailureCode.PROVIDER_UNAVAILABLE
                })
            }
            val places = json?.optJSONArray("places") ?: throw NearbyFailure(NearbyFailureCode.PROVIDER_UNAVAILABLE)
            return buildList {
                for (index in 0 until places.length()) {
                    val row = places.optJSONObject(index) ?: continue
                    add(NearbyPlace(row.optString("id"), row.optString("name"), row.optString("address"), row.optString("phone"),
                        row.optDouble("lat", Double.NaN), row.optDouble("lng", Double.NaN), row.optDouble("distance", Double.NaN)))
                }
            }
        } catch (e: NearbyFailure) { throw e
        } catch (e: CancellationException) { throw e
        } catch (e: IOException) { throw NearbyFailure(NearbyFailureCode.OFFLINE, e)
        } catch (e: Exception) { throw NearbyFailure(NearbyFailureCode.PROVIDER_UNAVAILABLE, e)
        } finally { active.compareAndSet(connection, null); connection?.disconnect() }
    }
}

class HttpsMapCapabilitiesAdapter(private val baseUrl: String, private val io: CoroutineDispatcher) : MapCapabilitiesPort {
    override suspend fun load(): MapCapabilities = withContext(io) {
        if (baseUrl.isBlank() || !baseUrl.startsWith("https://", ignoreCase = true)) return@withContext MapCapabilities()
        var connection: HttpURLConnection? = null
        try {
            connection = URL(baseUrl.trimEnd('/') + "/api/map-services").openConnection() as HttpURLConnection
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode !in 200..299) return@withContext MapCapabilities()
            MapCapabilities(JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }).optBoolean("tmap", false))
        } catch (cancelled: CancellationException) { throw cancelled
        } catch (_: Exception) { MapCapabilities()
        } finally { connection?.disconnect() }
    }
}
