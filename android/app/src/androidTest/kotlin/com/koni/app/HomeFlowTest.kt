package com.koni.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.koni.adapters.AndroidLanguagePreference
import com.koni.adapters.RoomLearningStore
import com.koni.core.AppLanguage
import com.koni.core.IdSource
import com.koni.core.PrepareLearningCommit
import com.koni.core.CommitResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class HomeFlowTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun firstLaunchSixLanguagesAndScopeSelectionSurviveRelaunch() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        runBlocking {
            RoomLearningStore.open(context, Dispatchers.IO).use { store ->
                val reset = PrepareLearningCommit(object : IdSource { override fun nextId() = java.util.UUID.randomUUID().toString() }).reset(store.snapshot())
                check(store.commit(reset) is CommitResult.Applied)
            }
            AndroidLanguagePreference(context, Dispatchers.IO).save(AppLanguage.KO)
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            try {
            compose.waitUntil(30_000) { compose.onAllNodes(hasTestTag("intro_start")).fetchSemanticsNodes().isNotEmpty() }
            compose.onAllNodes(hasTestTag("tab_HOME")).assertCountEquals(0)
            for (language in AppLanguage.entries) {
                compose.onNodeWithTag("home_list").performScrollToNode(hasTestTag("language_menu"))
                compose.onNodeWithTag("language_menu").performClick()
                compose.onNodeWithTag("language_${language.code}").performClick()
                compose.waitUntil(10_000) { runBlocking { AndroidLanguagePreference(context, Dispatchers.IO).saved() } == language.code }
                compose.onNodeWithTag("language_menu").assertTextContains(language.label)
                compose.onNodeWithTag("home_list").performScrollToNode(hasTestTag("daily_korean"))
                compose.onNodeWithTag("daily_korean").assertExists()
                compose.onNodeWithTag("daily_meaning").assertExists()
            }
            compose.onNodeWithTag("intro_start").performClick()
            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("scope_count")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("scope_count").assertTextContains("100", substring = true)
            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("lesson_close") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("lesson_close").performClick()
            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("tab_HOME")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("tab_HOME").performClick()
            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("home_list")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("home_list").performScrollToNode(hasTestTag("scope_FOOD"))
            compose.onNodeWithTag("scope_FOOD").performClick()
            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("scope_count") and hasText("23", substring = true)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("scope_count").assertTextContains("23", substring = true)
            compose.waitForIdle()
            it.recreate()
            compose.waitUntil(30_000) { compose.onAllNodes(hasTestTag("scope_count")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("scope_count").assertTextContains("23", substring = true)
            compose.waitForIdle()
            } catch (failure: Throwable) {
                android.util.Log.e("KoniPhase2", "Home flow assertion failed before scenario cleanup", failure)
                throw failure
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(30_000) { compose.onAllNodes(hasTestTag("tab_HOME")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("language_menu").assertTextContains("Tiếng Việt")
            compose.onAllNodes(hasTestTag("intro_start")).assertCountEquals(0)
            compose.onNodeWithTag("language_menu").performClick()
            compose.onNodeWithTag("language_ko").performClick()
            compose.waitForIdle()
        }
    }
}
