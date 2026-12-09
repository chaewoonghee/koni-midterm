package com.koni.app

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.koni.adapters.BundledCatalogAdapter
import com.koni.app.ui.*
import com.koni.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class RestaurantGuideScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun allLanguagesSituationsAndKoreanVoiceAreReachableOnlyFromRestaurantSigns() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val catalog = BundledCatalogAdapter(context.assets, Dispatchers.IO).load()
        val sign = catalog.signs.first { RestaurantGuideRules.isAvailable(it) }
        val voice = FakeVoice()
        val audio = PronunciationViewModel(voice, PlayPronunciation(voice), Dispatchers.Main.immediate)
        val language = mutableStateOf(AppLanguage.JA)
        compose.setContent { KoniTheme { RestaurantGuideScreen(sign, catalog, language.value, audio) {} } }
        compose.onNodeWithTag("restaurant_guide_title").assertTextEquals("食堂で使える韓国語")
        compose.onNodeWithTag("restaurant_phrase_arrival_0").assertExists()
        compose.onNodeWithText("안녕하세요.").assertExists()
        compose.onNodeWithText("こんにちは。").assertExists()
        compose.onNodeWithTag("party_increase").performClick()
        compose.onNodeWithText("세 명이에요.").assertExists()
        compose.onNodeWithTag("restaurant_speak_arrival_0").performClick()
        compose.waitUntil(5_000) { !audio.state.value.playing }
        assertEquals("안녕하세요.", voice.lastText)
        compose.onNodeWithTag("restaurant_audio_error").assertExists()

        for (locale in AppLanguage.entries) {
            compose.runOnIdle { language.value = locale }
            compose.waitForIdle()
            compose.onNodeWithTag("restaurant_guide_title").assertTextEquals(catalog.label(locale, "restaurant_title"))
            if (locale != AppLanguage.KO) compose.onNodeWithText(catalog.label(locale, "restaurant_phrase_0")).assertExists()
        }
        compose.onNodeWithTag("restaurant_tab_order").performScrollTo().performClick()
        compose.onNodeWithTag("restaurant_phrase_order_0").assertExists()
        compose.onNodeWithTag("restaurant_tab_meal").performScrollTo().performClick()
        compose.onNodeWithTag("restaurant_phrase_meal_0").assertExists()
        compose.onNodeWithTag("restaurant_tab_pay").performScrollTo().performClick()
        compose.onNodeWithTag("restaurant_phrase_pay_0").assertExists()
        assertFalse(RestaurantGuideRules.isAvailable(sign.copy(category = "shops")))
        assertFalse(RestaurantGuideRules.isAvailable(sign.copy(brand = true)))
        audio.stop()
    }

    private class FakeVoice : PronunciationPort {
        var lastText = ""
        override suspend fun clip(path: String) = SpeechResult.UNAVAILABLE
        override suspend fun korean(text: String): SpeechResult { lastText = text; return SpeechResult.UNAVAILABLE }
        override fun stop() = Unit
    }
}
