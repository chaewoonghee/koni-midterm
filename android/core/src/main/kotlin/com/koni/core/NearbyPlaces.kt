package com.koni.core

import kotlin.math.*

data class GeoPoint(val latitude: Double, val longitude: Double, val accuracyMeters: Double, val capturedAt: Long)
data class NearbyPlaceProfile(val label: String, val query: String, val categoryCode: String)
data class NearbyPlace(
    val id: String, val name: String, val address: String, val phone: String,
    val latitude: Double, val longitude: Double, val distanceMeters: Double,
)

fun interface NearbySearchPort {
    suspend fun search(location: GeoPoint, profile: NearbyPlaceProfile): List<NearbyPlace>
}
fun interface CurrentLocationPort { suspend fun current(): GeoPoint }

enum class NearbyFailureCode { INVALID_REQUEST, PERMISSION_DENIED, LOCATION_DISABLED, LOCATION_TIMEOUT, LOCATION_UNAVAILABLE, OFFLINE, NOT_CONFIGURED, RATE_LIMITED, PROVIDER_UNAVAILABLE, CANCELLED }
class NearbyFailure(val code: NearbyFailureCode, cause: Throwable? = null) : RuntimeException(code.name, cause)

/** Profiles deliberately mirror the prototype's explicitly supported phrases; unknown signs are not guessed. */
object NearbyPlacesRules {
    private val profiles = mapOf(
        "tourist-information-sign" to Triple("관광안내소", "관광안내소", ""),
        "customer-service-sign" to Triple("고객센터", "고객센터", ""),
        "post-office-sign" to Triple("우체국", "우체국", ""),
        "hospital-sign" to Triple("병원", "병원", "HP8"),
        "emergency-room-sign" to Triple("응급실", "응급실", ""),
        "police-station-sign" to Triple("경찰서", "경찰서", ""),
        "lost-property-sign" to Triple("분실물센터", "분실물센터", ""),
        "information-desk-sign" to Triple("안내데스크", "안내데스크", ""),
        "coin-laundry-sign" to Triple("코인세탁소", "코인세탁소", ""),
        "bus-stop-sign" to Triple("버스 정류장", "버스정류장", ""),
        "airport-railroad-sign" to Triple("공항철도", "공항철도역", ""),
        "pharmacy-word" to Triple("약국", "약국", "PM9"),
        "bank-word" to Triple("은행", "은행", "BK9"),
        "exchange-word" to Triple("환전소", "환전소", ""),
        "restroom" to Triple("화장실", "공중화장실", ""),
        "laundry" to Triple("세탁소", "세탁소", ""),
        "repairs" to Triple("옷 수선점", "옷수선", ""),
        "rest-area" to Triple("휴게소", "휴게소", ""),
        "atm-sign" to Triple("현금인출기", "현금인출기", ""),
        "storage-lockers-sign" to Triple("물품보관함", "물품보관함", ""),
        "smoking-area" to Triple("흡연구역", "흡연구역", ""),
        "taxi-stand-sign" to Triple("택시 승강장", "택시승강장", ""),
        "platform-sign" to Triple("기차역·지하철역", "역", ""),
        "takeout" to Triple("음식점", "음식점", "FD6"),
        "snacks" to Triple("분식집", "분식", "FD6"),
        "entrance-word" to Triple("지하철역", "지하철역", "SW8"),
        "exit" to Triple("지하철역", "지하철역", "SW8"),
    )

    fun profile(sign: Sign?): NearbyPlaceProfile? {
        if (sign == null) return null
        if (sign.brand) return NearbyPlaceProfile(sign.ko, sign.ko, "")
        return profiles[sign.id]?.let { NearbyPlaceProfile(it.first, it.second, it.third) }
    }
}

object GeoDistance {
    fun meters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadius = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = (sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)).coerceIn(0.0, 1.0)
        return earthRadius * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
}

class SearchNearbyPlaces(private val nearby: NearbySearchPort) {
    suspend operator fun invoke(location: GeoPoint, profile: NearbyPlaceProfile): List<NearbyPlace> {
        if (!location.latitude.isFinite() || !location.longitude.isFinite() || abs(location.latitude) > 90 || abs(location.longitude) > 180 ||
            !location.accuracyMeters.isFinite() || location.accuracyMeters < 0 || profile.query.isBlank() || profile.query.length > 80 ||
            profile.categoryCode !in setOf("", "PM9", "BK9", "FD6", "HP8", "SW8")) throw NearbyFailure(NearbyFailureCode.INVALID_REQUEST)
        return nearby.search(location, profile).asSequence()
            .filter { it.id.isNotBlank() && it.name.isNotBlank() && it.latitude.isFinite() && it.longitude.isFinite() && abs(it.latitude) <= 90 && abs(it.longitude) <= 180 && it.distanceMeters.isFinite() && it.distanceMeters in 0.0..20_000.0 }
            .map { it.copy(distanceMeters = GeoDistance.meters(location.latitude, location.longitude, it.latitude, it.longitude)) }
            .filter { it.distanceMeters <= 20_000 }
            .sortedBy { it.distanceMeters }
            .distinctBy { it.id }
            .take(15)
            .toList()
    }
}
