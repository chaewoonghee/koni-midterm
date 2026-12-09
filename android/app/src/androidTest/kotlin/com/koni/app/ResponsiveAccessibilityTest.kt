package com.koni.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.File
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.view.ViewGroup
import com.koni.app.ui.*
import com.koni.core.AppLanguage
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ResponsiveAccessibilityTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private var originalLanguageCode: String? = null

    @Before fun ensureOnboarded() {
        compose.waitUntil(30_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("intro_start")).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(androidx.compose.ui.test.hasTestTag("tab_HOME")).fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodes(androidx.compose.ui.test.hasTestTag("intro_start")).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("intro_start").performClick()
            compose.waitUntil(15_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("tab_HOME")).fetchSemanticsNodes().isNotEmpty() }
        }
        if (originalLanguageCode == null) {
            compose.onNodeWithTag("tab_MORE").performClick()
            if (!exists("settings_language")) compose.onNodeWithTag("more_item_2").performScrollTo().performClick()
            val currentLabel = compose.onNodeWithTag("settings_language").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString { it.text }
            originalLanguageCode = languageLabels.entries.firstOrNull { it.value == currentLabel }?.key
                ?: error("Unknown initial language label: $currentLabel")
        }
    }

    @After fun restoreOriginalLanguage() {
        if (!exists("tab_MORE")) return
        compose.onNodeWithTag("tab_MORE").performClick()
        if (exists("screen_MORE")) compose.onNodeWithTag("more_item_2").performScrollTo().performClick()
        if (exists("settings_language")) {
            compose.onNodeWithTag("settings_language").performClick()
            val code = originalLanguageCode ?: "ko"
            compose.onNodeWithTag("settings_language_$code").performClick()
            compose.waitForIdle()
            compose.onNodeWithTag("settings_language").assertTextEquals(languageLabels.getValue(code))
        }
    }

    private val languageLabels = listOf("한국어", "English", "日本語", "简体中文", "繁體中文", "Tiếng Việt")
        .zip(AppLanguage.entries.map { it.code }).associate { (label, code) -> code to label }

    private fun renderAt(width: Int, fontScale: Float = 1f) {
        val override = DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, 800.dp))
            .then(DeviceConfigurationOverride.FontScale(fontScale))
        compose.activity.runOnUiThread {
            val root = compose.activity.findViewById<ViewGroup>(android.R.id.content)
            (root.getChildAt(0) as ComposeView).setContent { DeviceConfigurationOverride(override) { RenderApplication() } }
        }
        compose.waitForIdle()
        compose.waitUntil(30_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("tab_HOME")).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun exists(tag: String) = compose.onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    @Composable private fun RenderApplication() {
        KoniTheme {
            val factory = (LocalContext.current.applicationContext as KoniApplication).shellFactory
            val shell: ShellViewModel = viewModel(factory = factory)
            val home: HomeViewModel = viewModel(factory = factory)
            val learning: LearningViewModel = viewModel(factory = factory)
            val quiz: QuizViewModel = viewModel(factory = factory)
            val pronunciation: PronunciationViewModel = viewModel(factory = factory)
            val capture: PhotoCaptureViewModel = viewModel(factory = factory)
            val notebook: TravelNotebookViewModel = viewModel(factory = factory)
            val journal: PlaceJournalViewModel = viewModel(factory = factory)
            val nearby: NearbyPlacesViewModel = viewModel(factory = factory)
            val offline: OfflineStudyViewModel = viewModel(factory = factory)
            KoniShell(shell, home, learning, quiz, pronunciation, capture, notebook, journal, nearby, offline)
        }
    }

    @Test fun sixLanguagesAndSupportedWidthsKeepAllPrimaryTabsReachable() {
        for (width in listOf(320, 360, 390, 430)) {
            for (language in AppLanguage.entries) {
                renderAt(width, if (width == 320) 1.35f else 1f)
                compose.onNodeWithTag("tab_MORE").performClick()
                if (exists("screen_MORE")) compose.onNodeWithTag("screen_MORE").assertIsDisplayed()
                else compose.onNodeWithTag("settings_language").assertIsDisplayed()
                if (!exists("settings_language")) compose.onNodeWithTag("more_item_2").performScrollTo().performClick()
                compose.onNodeWithTag("settings_language").performClick()
                compose.onNodeWithTag("settings_language_${language.code}").performClick()
                compose.onNodeWithTag("tab_HOME").performClick()
                for (tab in listOf("HOME", "LEARN", "CAPTURE", "NOTEBOOK", "MORE")) {
                    compose.onNodeWithTag("tab_$tab").assertIsDisplayed()
                    compose.onNodeWithTag("tab_$tab").performClick()
                    if (tab == "MORE") {
                        if (exists("settings_language")) compose.onNodeWithTag("settings_language").assertIsDisplayed()
                        else compose.onNodeWithTag("screen_MORE").assertIsDisplayed()
                    } else compose.onNodeWithTag("screen_$tab").assertIsDisplayed()
                    if (width == 390) {
                        val directory = File(compose.activity.getExternalFilesDir(null), "reference-ui-evidence").apply { mkdirs() }
                        File(directory, "reference-${language.code}-$tab.png").outputStream().use {
                            compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                        }
                    }
                    val unlabeled = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { node ->
                        val hasText = node.config.contains(SemanticsProperties.Text) && node.config[SemanticsProperties.Text].isNotEmpty()
                        val hasDescription = node.config.contains(SemanticsProperties.ContentDescription) && node.config[SemanticsProperties.ContentDescription].isNotEmpty()
                        !hasText && !hasDescription
                    }
                    assertTrue("Unlabeled touch action at ${width}dp / ${language.code} / $tab: ${unlabeled.map { it.config }}", unlabeled.isEmpty())
                }
            }
        }
    }

    @Test fun largeTextRemainsScrollableAndRatingActionsStayReachableOnNarrowScreen() {
        renderAt(320, 1.8f)
        compose.onNodeWithTag("tab_LEARN").performClick()
        compose.onNodeWithTag("learn_picker").assertIsDisplayed()
        compose.onNodeWithTag("learn_quiz").assertIsDisplayed()
        compose.onNodeWithTag("learn_picker").performScrollToNode(androidx.compose.ui.test.hasTestTag("learn_scope_ALL"))
        compose.onNodeWithTag("learn_scope_ALL").assertIsDisplayed()
        compose.onNodeWithTag("learn_scope_ALL").performClick()
        compose.onNodeWithTag("study_start").performClick()
        compose.waitUntil(20_000) { exists("lesson_close") }
        compose.onNodeWithTag("lesson_progress").assertIsDisplayed()
        compose.onNodeWithTag("rating_REVIEW_AGAIN").assertIsDisplayed()
        compose.onNodeWithTag("rating_KNOWN").assertIsDisplayed()
    }
}
