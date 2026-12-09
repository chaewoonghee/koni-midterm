package com.koni.app.ui

import com.koni.core.*
import androidx.lifecycle.SavedStateHandle
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @Test fun `selected scope is restored from Android saved state`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val saved = SavedStateHandle(mapOf("scope" to "FOOD"))
            val vm = model(MemoryOnboarding(), MemoryLanguage(), saved)
            advanceUntilIdle()
            assertEquals(SignScope.FOOD, vm.state.value.scope)
            vm.begin(SignScope.BRANDS)
            assertEquals("BRANDS", saved.get<String>("scope"))
        } finally { Dispatchers.resetMain() }
    }
    @Test fun `failed onboarding save keeps intro visible and successful retry survives reload`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val onboarding = MemoryOnboarding()
            val language = MemoryLanguage()
            val vm = model(onboarding, language)
            advanceUntilIdle()
            assertFalse(vm.state.value.snapshot!!.onboarded)
            onboarding.fail = true
            assertFalse(vm.begin(SignScope.FOOD))
            assertFalse(vm.state.value.snapshot!!.onboarded)
            assertNotNull(vm.state.value.error)
            onboarding.fail = false
            assertTrue(vm.begin(SignScope.FOOD))
            assertTrue(vm.state.value.snapshot!!.onboarded)
            assertEquals(SignScope.FOOD, vm.state.value.scope)
            val reloaded = model(onboarding, language)
            advanceUntilIdle()
            assertTrue(reloaded.state.value.snapshot!!.onboarded)
        } finally { Dispatchers.resetMain() }
    }

    @Test fun `language save failure does not change display and successful change preserves scope`() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val language = MemoryLanguage()
            val vm = model(MemoryOnboarding(), language)
            advanceUntilIdle()
            vm.begin(SignScope.BRANDS)
            language.fail = true
            vm.changeLanguage(AppLanguage.VI)
            assertEquals(AppLanguage.KO, vm.state.value.snapshot!!.language)
            language.fail = false
            vm.changeLanguage(AppLanguage.VI)
            assertEquals(AppLanguage.VI, vm.state.value.snapshot!!.language)
            assertEquals(SignScope.BRANDS, vm.state.value.scope)
            assertEquals("간판0", vm.state.value.snapshot!!.catalog.signs.first().ko)
            assertEquals("vi", language.value)
        } finally { Dispatchers.resetMain() }
    }

    private fun model(onboarding: MemoryOnboarding, language: MemoryLanguage, saved: SavedStateHandle = SavedStateHandle()): HomeViewModel {
        val signs = List(7) { Sign("s$it", "간판$it", "food", false, "gan-pan", "file.jpg", true,
            mapOf(AppLanguage.EN to SignTranslation("Sign", "Context", "Tip"))) }
        val load = LoadHome(CatalogPort { SignCatalog(signs, signs.map { it.id }, emptyMap()) }, onboarding, language, listOf("ko-KR"))
        return HomeViewModel(load, onboarding, language, BundledImagePort { byteArrayOf() }, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), Dispatchers.Main, Dispatchers.Main, saved)
    }
    private class MemoryOnboarding : OnboardingPort {
        var done = false
        var fail = false
        override suspend fun completed() = done
        override suspend fun complete() { check(!fail); done = true }
    }
    private class MemoryLanguage : LanguagePreferencePort {
        var value: String? = null
        var fail = false
        override suspend fun saved() = value
        override suspend fun save(language: AppLanguage) { check(!fail); value = language.code }
    }
}
