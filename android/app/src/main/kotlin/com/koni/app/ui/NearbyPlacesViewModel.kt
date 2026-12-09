package com.koni.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koni.core.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class NearbyPlacesUiState(
    val loading: Boolean = false,
    val places: List<NearbyPlace> = emptyList(),
    val origin: GeoPoint? = null,
    val accuracyMeters: Double? = null,
    val error: NearbyFailureCode? = null,
    val searched: Boolean = false,
    val tmapEnabled: Boolean = false,
)

class NearbyPlacesViewModel(
    private val location: CurrentLocationPort,
    private val search: SearchNearbyPlaces,
    private val io: CoroutineDispatcher,
    private val mapCapabilities: MapCapabilitiesPort = MapCapabilitiesPort { MapCapabilities() },
) : ViewModel() {
    private val mutable = MutableStateFlow(NearbyPlacesUiState())
    val state = mutable.asStateFlow()
    private var job: Job? = null
    private var capabilityJob: Job? = null
    private var generation = 0L
    private var screenGeneration = 0L

    fun loadMapCapabilities() {
        capabilityJob?.cancel()
        val token = screenGeneration
        capabilityJob = viewModelScope.launch(io) {
            val enabled = runCatching { mapCapabilities.load().tmapEnabled }.getOrDefault(false)
            if (token == screenGeneration) mutable.value = mutable.value.copy(tmapEnabled = enabled)
        }
    }

    fun find(profile: NearbyPlaceProfile) {
        job?.cancel()
        val token = ++generation
        mutable.value = NearbyPlacesUiState(loading = true, tmapEnabled = mutable.value.tmapEnabled)
        job = viewModelScope.launch(io) {
            try {
                val point = location.current()
                if (token != generation) return@launch
                val places = search(point, profile)
                if (token == generation) mutable.value = NearbyPlacesUiState(places = places, origin = point, accuracyMeters = point.accuracyMeters, searched = true, tmapEnabled = mutable.value.tmapEnabled)
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (failure: NearbyFailure) {
                if (token == generation) mutable.value = NearbyPlacesUiState(error = failure.code, searched = true, tmapEnabled = mutable.value.tmapEnabled)
            } catch (_: Exception) {
                if (token == generation) mutable.value = NearbyPlacesUiState(error = NearbyFailureCode.PROVIDER_UNAVAILABLE, searched = true, tmapEnabled = mutable.value.tmapEnabled)
            }
        }
    }

    fun reset() {
        screenGeneration++
        generation++
        job?.cancel(); job = null
        capabilityJob?.cancel(); capabilityJob = null
        mutable.value = NearbyPlacesUiState()
    }

    override fun onCleared() { reset() }
}
