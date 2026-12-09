package com.koni.adapters

import com.koni.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class HttpsNearbySearchAdapterTest {
    @Test fun `missing server is reported without fabricating results`() = runBlocking {
        val failure = runCatching {
            HttpsNearbySearchAdapter("", Dispatchers.IO).search(GeoPoint(37.5, 127.0, 30.0, 1L), NearbyPlaceProfile("약국", "약국", "PM9"))
        }.exceptionOrNull() as NearbyFailure
        assertEquals(NearbyFailureCode.NOT_CONFIGURED, failure.code)
    }

    @Test fun `non https server is rejected`() = runBlocking {
        val failure = runCatching {
            HttpsNearbySearchAdapter("http://localhost:4175", Dispatchers.IO).search(GeoPoint(37.5, 127.0, 30.0, 1L), NearbyPlaceProfile("약국", "약국", "PM9"))
        }.exceptionOrNull() as NearbyFailure
        assertEquals(NearbyFailureCode.INVALID_REQUEST, failure.code)
    }

    @Test fun `missing or non https map capability endpoint keeps tmap disabled`() = runBlocking {
        assertEquals(MapCapabilities(tmapEnabled = false), HttpsMapCapabilitiesAdapter("", Dispatchers.IO).load())
        assertEquals(MapCapabilities(tmapEnabled = false), HttpsMapCapabilitiesAdapter("http://localhost:4175", Dispatchers.IO).load())
    }
}
