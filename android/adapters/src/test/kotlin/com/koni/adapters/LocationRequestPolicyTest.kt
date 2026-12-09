package com.koni.adapters

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test

class LocationRequestPolicyTest {
    @Test fun whenBothProvidersTimeOutTheRequestFinishesInsteadOfWaitingForever() = runBlocking {
        withTimeout(2_000) {
            val failure = runCatching {
                requestCurrentFromProviders(listOf("gps", "network")) {
                    withTimeout(10) { delay(100); "fix" }
                }
            }.exceptionOrNull()
            assertTrue(failure is TimeoutCancellationException)
        }
    }
    @Test fun successfulNetworkFixCancelsTheSilentGpsRequest() = runBlocking {
        var cancelled = false
        val point = requestCurrentFromProviders(listOf("gps", "network")) {
            if (it == "gps") try { awaitCancellation() } finally { cancelled = true }
            else "network-fix"
        }
        assertEquals("network-fix", point)
        assertEquals(true, cancelled)
    }
    @Test fun networkLocationCanSucceedWhenIndoorGpsCannotReturnAFix() = runBlocking {
        val point = requestCurrentFromProviders(listOf("gps", "network")) {
            if (it == "gps") error("Indoor GPS unavailable") else "network-fix"
        }
        assertEquals("network-fix", point)
    }
}
