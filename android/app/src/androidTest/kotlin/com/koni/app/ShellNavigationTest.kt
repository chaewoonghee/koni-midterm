package com.koni.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.Before
import org.junit.Assert.assertFalse
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ShellNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before fun completeIntroIfNeeded() {
        compose.waitUntil(30_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("intro_start")).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(androidx.compose.ui.test.hasTestTag("tab_HOME")).fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodes(androidx.compose.ui.test.hasTestTag("intro_start")).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("intro_start").performClick()
            compose.waitUntil(10_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("tab_HOME")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("tab_HOME").performClick()
        }
    }

    @Test fun allFiveNativeTabsAreReachable() {
        for (tab in listOf("HOME", "LEARN", "CAPTURE", "NOTEBOOK", "MORE")) {
            compose.onNodeWithTag("tab_$tab").performClick()
            compose.onNodeWithTag("screen_$tab").assertIsDisplayed()
            compose.onNodeWithTag("tab_$tab").assertIsSelected()
        }
    }

    @Test fun returningToMoreAfterSettingsShowsTheMenuRoot() {
        compose.onNodeWithTag("tab_MORE").performClick()
        compose.onNodeWithTag("more_item_2").performClick()
        compose.onNodeWithTag("settings_language").assertIsDisplayed()
        compose.onNodeWithTag("tab_HOME").performClick()
        compose.onNodeWithTag("tab_MORE").performClick()
        compose.onNodeWithTag("screen_MORE").assertIsDisplayed()
        compose.onNodeWithTag("more_item_2").assertIsDisplayed()
    }

    @Test fun captureTabOffersCameraAndSystemPhotoPickerWithoutBroadStoragePermissions() {
        compose.onNodeWithTag("tab_CAPTURE").performClick()
        compose.onNodeWithTag("screen_CAPTURE").assertIsDisplayed()
        compose.onNodeWithTag("capture_camera").assertIsDisplayed()
        compose.onNodeWithTag("capture_choose").assertIsDisplayed()
        compose.onNodeWithText("촬영 사진은 자동 저장되고, 기기에서 고른 사진은 저장 버튼을 눌러야 보관돼요. 사진은 이 기기 안에만 저장됩니다.").assertIsDisplayed()
        val requested = compose.activity.packageManager.getPackageInfo(compose.activity.packageName, android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
        assertFalse(requested.any { it in setOf("android.permission.CAMERA", "android.permission.READ_EXTERNAL_STORAGE", "android.permission.READ_MEDIA_IMAGES") })
    }

    @Test fun moreSettingsExposeLanguageLayoutSourcesAndSafeResetConfirmation() {
        compose.onNodeWithTag("tab_MORE").performClick()
        compose.onNodeWithTag("screen_MORE").assertIsDisplayed()
        compose.onNodeWithTag("more_item_2").performClick()
        compose.onNodeWithTag("settings_language").assertIsDisplayed()
        compose.onNodeWithTag("settings_language").performClick()
        compose.onNodeWithTag("settings_language_ja").performClick()
        compose.onNodeWithTag("settings_layout_KNOWN_LEFT").performClick()
        compose.onNodeWithTag("settings_sources").performClick()
        compose.onNodeWithTag("photo_source_pharmacy-word").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("more_detail_back").performClick()
        compose.onNodeWithTag("settings_reset").performClick()
        compose.onNodeWithTag("settings_reset_cancel").performClick()
        compose.onNodeWithTag("settings_reset").assertIsDisplayed()
        compose.onNodeWithTag("settings_reset").performClick()
        compose.onNodeWithTag("settings_reset_confirm").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("intro_start")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("language_menu").assertTextContains("日本語")
        compose.onNodeWithTag("intro_start").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("lesson_close")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("lesson_close").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("tab_HOME")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("tab_HOME").performClick()
        compose.onNodeWithTag("screen_HOME").assertIsDisplayed()
    }

    @Test fun offlineStudyPreparesASelfContainedPackFromASelectedCategory() {
        compose.onNodeWithTag("tab_MORE").performClick()
        compose.onNodeWithTag("more_item_1").performClick()
        compose.onNodeWithTag("offline_scope").performClick()
        compose.onNodeWithTag("offline_scope_FOOD").performClick()
        compose.onNodeWithTag("offline_prepare").performClick()
        compose.waitUntil(45_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("offline_pack_size")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("offline_pack_size").assertIsDisplayed()
        compose.onNodeWithTag("offline_save").assertIsDisplayed()
    }

    @Test fun homeTabReturnsHomeInsteadOfRestoringThePreviouslySavedChild() {
        for (tab in listOf("LEARN", "MORE", "LEARN")) {
            compose.onNodeWithTag("tab_$tab").performClick()
            compose.onNodeWithTag("screen_$tab").assertIsDisplayed()
            compose.onNodeWithTag("tab_HOME").performClick()
            compose.onNodeWithTag("screen_HOME").assertIsDisplayed()
            compose.onNodeWithTag("tab_HOME").assertIsSelected()
        }
    }

    @Test fun selectedScreenSurvivesActivityRecreation() {
        compose.onNodeWithTag("tab_NOTEBOOK").performClick()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("screen_NOTEBOOK").assertIsDisplayed()
        compose.onNodeWithTag("tab_NOTEBOOK").assertIsSelected()
    }

    @Test fun repeatedTabSelectionDoesNotAddExtraBackStackEntries() {
        repeat(3) { compose.onNodeWithTag("tab_LEARN").performClick() }
        compose.onNodeWithTag("tab_MORE").performClick()
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("screen_HOME").assertIsDisplayed()
        compose.onNodeWithTag("tab_HOME").assertIsSelected()
    }
}
