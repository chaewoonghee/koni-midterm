package com.koni.core

enum class TravelMode(val kakao: String, val google: String, val naver: String) {
    WALK("walk", "walking", "walk"), TRANSIT("traffic", "transit", "public"), CAR("car", "driving", "car"),
}

data class MapCapabilities(val tmapEnabled: Boolean = false)
fun interface MapCapabilitiesPort { suspend fun load(): MapCapabilities }

/** External map URLs contain only user-selected destinations and coordinates; provider credentials stay server-side. */
object MapLinkRules {
    fun googleDirections(origin: GeoPoint, destination: NearbyPlace, mode: TravelMode): String =
        "https://www.google.com/maps/dir/?" + query(listOf(
            "api" to "1", "origin" to coords(origin.latitude, origin.longitude),
            "destination" to coords(destination.latitude, destination.longitude), "travelmode" to mode.google,
        ))

    fun kakaoDirections(origin: GeoPoint, destination: NearbyPlace, mode: TravelMode): String =
        "https://map.kakao.com/link/by/${mode.kakao}/" + path("현재 위치") + ",${origin.latitude},${origin.longitude}/" +
            path(destination.name) + ",${destination.latitude},${destination.longitude}"

    fun naverAppDirections(appName: String, origin: GeoPoint, destination: NearbyPlace, mode: TravelMode): String =
        "nmap://route/${mode.naver}?" + query(listOf(
            "slat" to origin.latitude.toString(), "slng" to origin.longitude.toString(), "sname" to "현재 위치",
            "dlat" to destination.latitude.toString(), "dlng" to destination.longitude.toString(), "dname" to destination.name,
            "appname" to appName,
        ))

    fun naverWebSearchFallback(destination: NearbyPlace): String =
        "https://map.naver.com/p/search/" + path("${destination.name} ${destination.address}")

    fun tmapProxyRoute(httpsBaseUrl: String, destination: NearbyPlace): String {
        require(httpsBaseUrl.startsWith("https://", ignoreCase = true))
        return httpsBaseUrl.trimEnd('/') + "/maps/tmap?" + query(listOf(
            "kind" to "route", "name" to destination.name,
            "lat" to destination.latitude.toString(), "lng" to destination.longitude.toString(),
        ))
    }

    private fun coords(latitude: Double, longitude: Double) = "$latitude,$longitude"
    private fun query(values: List<Pair<String, String>>) = values.joinToString("&") { (key, value) -> "$key=${encode(value)}" }
    private fun path(value: String) = encode(value)
    /** RFC 3986 percent-encoding without a java.net dependency in the domain module. */
    private fun encode(value: String): String = buildString {
        value.toByteArray(Charsets.UTF_8).forEach { byte ->
            val code = byte.toInt() and 0xff
            if (code in 'a'.code..'z'.code || code in 'A'.code..'Z'.code || code in '0'.code..'9'.code || code == 45 || code == 46 || code == 95 || code == 126) {
                append(code.toChar())
            } else {
                append('%')
                append("0123456789ABCDEF"[code ushr 4])
                append("0123456789ABCDEF"[code and 0x0f])
            }
        }
    }
}
