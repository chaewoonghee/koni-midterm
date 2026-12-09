package com.koni.app.ui

import com.koni.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NearbyPlacesViewModelTest {
    @Test fun `location is used for a search but not copied into durable model`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
        val location = GeoPoint(37.5, 127.0, 20.0, 123L)
        val vm = NearbyPlacesViewModel(CurrentLocationPort { location }, SearchNearbyPlaces(NearbySearchPort { _, _ -> listOf(NearbyPlace("1", "약국", "서울", "", 37.5001, 127.0, 9.0)) }), StandardTestDispatcher(testScheduler))
        vm.find(NearbyPlaceProfile("약국", "약국", "PM9"))
        advanceUntilIdle()
        assertTrue(vm.state.value.searched)
        assertEquals(1, vm.state.value.places.size)
        assertEquals(20.0, vm.state.value.accuracyMeters!!, 0.0)
        vm.reset()
        assertNull(vm.state.value.accuracyMeters)
        assertTrue(vm.state.value.places.isEmpty())
        } finally { Dispatchers.resetMain() }
    }

    @Test fun `permission errors surface without results`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
        val vm = NearbyPlacesViewModel(CurrentLocationPort { throw NearbyFailure(NearbyFailureCode.PERMISSION_DENIED) }, SearchNearbyPlaces(NearbySearchPort { _, _ -> emptyList() }), StandardTestDispatcher(testScheduler))
        vm.find(NearbyPlaceProfile("약국", "약국", "PM9"))
        advanceUntilIdle()
        assertEquals(NearbyFailureCode.PERMISSION_DENIED, vm.state.value.error)
        assertTrue(vm.state.value.places.isEmpty())
        } finally { Dispatchers.resetMain() }
    }
}
