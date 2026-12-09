package com.koni.core

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class NearbyPlacesTest {
    private val point = GeoPoint(37.5, 127.0, 25.0, 10L)

    @Test fun `profile supports prototype place phrases and brands`() {
        assertEquals("약국", NearbyPlacesRules.profile(sign("pharmacy-word"))?.query)
        assertEquals("HP8", NearbyPlacesRules.profile(sign("hospital-sign"))?.categoryCode)
        assertEquals("스타벅스", NearbyPlacesRules.profile(sign("brand-starbucks"))?.query)
        assertNull(NearbyPlacesRules.profile(sign("emergency-exit-sign")))
    }

    @Test fun `search filters invalid and distant places then sorts and limits`() = runTest {
        val entries = buildList {
            add(place("far", 37.8, 127.0))
            add(place("near", 37.5001, 127.0))
            add(place("bad-lat", 95.0, 127.0))
        add(place("bad-distance", 37.5, 127.0, -1.0))
            repeat(18) { add(place("p$it", 37.5002 + it * 0.00001, 127.0)) }
        }
        val result = SearchNearbyPlaces(FakeNearbySearchPort(entries))(point, NearbyPlaceProfile("약국", "약국", "PM9"))
        assertEquals(15, result.size)
        assertEquals("near", result.first().id)
        assertTrue(result.all { it.distanceMeters <= 20_000 })
        assertTrue(result.zipWithNext().all { (a, b) -> a.distanceMeters <= b.distanceMeters })
    }

    @Test fun `invalid location is rejected before provider call`() = runTest {
        val port = FakeNearbySearchPort(emptyList())
        val result = SearchNearbyPlaces(port).runCatching { invoke(GeoPoint(91.0, 0.0, 5.0, 1L), NearbyPlaceProfile("병원", "병원", "HP8")) }
        assertTrue(result.isFailure)
        assertEquals(0, port.calls)
    }

    @Test fun `duplicate provider ids keep the nearest coordinate`() = runTest {
        val farther = place("same", 37.501, 127.0)
        val nearest = place("same", 37.5001, 127.0)
        val result = SearchNearbyPlaces(FakeNearbySearchPort(listOf(farther, nearest)))(point, NearbyPlaceProfile("약국", "약국", "PM9"))
        assertEquals(1, result.size)
        assertEquals(GeoDistance.meters(point.latitude, point.longitude, nearest.latitude, nearest.longitude), result.single().distanceMeters, 0.001)
    }

    private fun sign(id: String) = Sign(id, if (id == "brand-starbucks") "스타벅스" else "표현", "places", id.startsWith("brand-"), "", "images/$id.jpg", false, emptyMap())
    private fun place(id: String, lat: Double, lng: Double, distance: Double = GeoDistance.meters(point.latitude, point.longitude, lat, lng)) = NearbyPlace(id, id, "", "", lat, lng, distance)
    private class FakeNearbySearchPort(private val result: List<NearbyPlace>) : NearbySearchPort {
        var calls = 0
        override suspend fun search(location: GeoPoint, profile: NearbyPlaceProfile): List<NearbyPlace> { calls++; return result }
    }
}
