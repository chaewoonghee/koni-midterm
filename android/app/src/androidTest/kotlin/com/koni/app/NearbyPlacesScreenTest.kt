package com.koni.app

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.koni.app.ui.*
import com.koni.core.*
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test

class NearbyPlacesScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun unconfiguredProxyShowsManualMapFallbackInEverySupportedLanguage() {
        val viewModel = NearbyPlacesViewModel(
            CurrentLocationPort { GeoPoint(37.5, 127.0, 50.0, 1L) },
            SearchNearbyPlaces(NearbySearchPort { _, _ -> throw NearbyFailure(NearbyFailureCode.NOT_CONFIGURED) }),
            Dispatchers.Main.immediate,
        )
        val sign = Sign("pharmacy-word", "약국", "places", false, "yakguk", "", false, emptyMap())
        val language = mutableStateOf(AppLanguage.KO)
        viewModel.find(NearbyPlacesRules.profile(sign)!!)
        compose.setContent { KoniTheme { NearbyPlacesScreen(viewModel, sign, language.value) {} } }
        compose.waitUntil(5_000) { viewModel.state.value.error == NearbyFailureCode.NOT_CONFIGURED }
        compose.onNodeWithTag("nearby_error").assertTextEquals("주변 장소 검색 서버가 아직 설정되지 않았어요. 아래 지도에서 직접 검색해 주세요.")
        compose.onNodeWithTag("nearby_kakao_search").assertIsDisplayed()
        compose.onNodeWithTag("nearby_naver_search").assertIsDisplayed()
        compose.onNodeWithTag("nearby_google_search").assertIsDisplayed()
        compose.onNodeWithTag("nearby_empty").assertDoesNotExist()
        for (locale in AppLanguage.entries) {
            compose.runOnIdle { language.value = locale }
            compose.onNodeWithTag("nearby_find").assertIsDisplayed()
            compose.onNodeWithTag("nearby_google_search").assertIsDisplayed()
        }
        viewModel.reset()
    }

    @Test fun routeActionsOfferTravelModesAndGateTmapOnServerCapability() {
        val destination = NearbyPlace("place-1", "약국 & 은행", "서울 중구", "", 37.57, 126.98, 400.0)
        val viewModel = NearbyPlacesViewModel(
            CurrentLocationPort { GeoPoint(37.5665, 126.978, 18.0, 100L) },
            SearchNearbyPlaces(NearbySearchPort { _, _ -> listOf(destination) }),
            Dispatchers.Main.immediate,
            MapCapabilitiesPort { MapCapabilities(tmapEnabled = true) },
        )
        val sign = Sign("pharmacy-word", "약국", "places", false, "yakguk", "", false, emptyMap())
        viewModel.find(NearbyPlacesRules.profile(sign)!!)
        compose.waitUntil(5_000) { viewModel.state.value.places.isNotEmpty() }
        compose.setContent { KoniTheme { NearbyPlacesScreen(viewModel, sign, AppLanguage.KO) {} } }
        compose.onNodeWithTag("route_mode_walk").assertIsDisplayed()
        compose.onNodeWithTag("route_mode_transit").assertIsDisplayed()
        compose.onNodeWithTag("route_mode_car").assertIsDisplayed()
        compose.onNodeWithTag("route_kakao_place-1").assertIsDisplayed()
        compose.onNodeWithTag("route_google_place-1").assertIsDisplayed()
        compose.onNodeWithTag("route_naver_place-1").assertIsDisplayed()
        compose.onNodeWithTag("route_tmap_place-1").assertDoesNotExist()
        compose.onNodeWithTag("route_mode_car").performClick()
        compose.waitUntil(5_000) { viewModel.state.value.tmapEnabled }
        compose.onNodeWithTag("route_tmap_place-1").assertIsDisplayed()
        viewModel.reset()
    }
}
