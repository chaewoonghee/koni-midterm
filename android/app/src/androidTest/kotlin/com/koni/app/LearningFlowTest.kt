package com.koni.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.File
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.platform.app.InstrumentationRegistry
import com.koni.adapters.*
import com.koni.app.ui.*
import com.koni.core.*
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class LearningFlowTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val models = ViewModelStore()
    private var database: RoomLearningStore? = null
    private lateinit var vm: LearningViewModel
    private lateinit var audio: PronunciationViewModel
    private var language by mutableStateOf(AppLanguage.KO)
    private val name = "phase5-ui-contract.db"
    private var selectedLanguage = "ko"
    private var failLanguageSave = false
    private val quizRequested = java.util.concurrent.atomic.AtomicBoolean(false)
    private lateinit var homeVm: HomeViewModel
    private var selectedLessonPhoto by mutableStateOf("")
    @After fun close() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync { models.clear() }
        database?.close()
        context.deleteDatabase(name)
    }
    private fun launch(layout: RatingLayout = RatingLayout.REVIEW_LEFT, badPhoto: Boolean = false,
        seed: ((SignCatalog) -> StoredLearning)? = null) {
        context.deleteDatabase(name)
        val store = RoomLearningStore.open(context, Dispatchers.IO, name)
        database = store
        val ids = SystemIdSource()
        val catalog = BundledCatalogAdapter(context.assets, Dispatchers.IO)
        runBlocking {
            val before = store.snapshot()
            val initial = seed?.invoke(catalog.load()) ?: before
            check(store.commit(PrepareLearningCommit(ids).change(before, initial.copy(onboarded = true, ratingLayout = layout))) is CommitResult.Applied)
        }
        val onboarding = object : OnboardingPort { override suspend fun completed() = true; override suspend fun complete() = Unit }
        selectedLanguage = "ko"
        failLanguageSave = false
        quizRequested.set(false)
        selectedLessonPhoto = ""
        val preference = object : LanguagePreferencePort {
            override suspend fun saved() = selectedLanguage
            override suspend fun save(language: AppLanguage) { check(!failLanguageSave); selectedLanguage = language.code }
        }
        val images = if (badPhoto) BundledImagePort { throw java.io.IOException("Test image unavailable") } else BundledImageAdapter(context.assets, Dispatchers.IO)
        val provider = ViewModelProvider(models, viewModelFactory {
            initializer { LearningViewModel(store, LearningRules(Clock.systemUTC(), ids), PrepareLearningCommit(ids), catalog, Dispatchers.Main.immediate, SavedStateHandle(mapOf("lesson" to (seed != null)))) }
            initializer { HomeViewModel(LoadHome(catalog, onboarding, preference, listOf("ko")), onboarding, preference, images,
                Clock.systemUTC(), Dispatchers.Default, Dispatchers.Main.immediate, SavedStateHandle()) }
            initializer {
                val pronunciation = AndroidPronunciation(context, Dispatchers.Main.immediate)
                PronunciationViewModel(pronunciation, PlayPronunciation(pronunciation), Dispatchers.Main.immediate)
            }
        })
        vm = provider[LearningViewModel::class.java]
        val home = provider[HomeViewModel::class.java]
        homeVm = home
        audio = provider[PronunciationViewModel::class.java]
        compose.setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            KoniTheme {
                LearningScreen(vm, state, home, language, audio = audio,
                    onReadPhoto = { selectedLessonPhoto = it.imagePath },
                    onQuiz = { quizRequested.set(true) }, onHome = {})
            }
        }
        compose.waitUntil(30_000) { vm.state.value.stored != null && vm.state.value.catalog != null }
        if (seed == null) compose.runOnIdle { vm.open(SignScope.ALL) }
        compose.waitUntil(10_000) { vm.state.value.showLesson && !vm.state.value.saving }
    }
    @Test fun photoViewerZoomPanResetAndCloseNeverRateTheCard() {
        launch()
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("photo_zoom")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("registered_sign_region").assertIsDisplayed()
        referenceShot("reference-lesson-photo")
        compose.onNodeWithTag("photo_zoom").performClick()
        compose.onNodeWithTag("photo_viewer").assertIsDisplayed()
        compose.onNodeWithTag("photo_zoom_in").performClick()
        compose.onNodeWithTag("photo_scale").assertTextContains("150", substring = true)
        compose.onNodeWithTag("photo_viewer_image").performTouchInput { swipeRight() }
        assertEquals(0, vm.state.value.stored!!.learning.session!!.cursor)
        compose.onNodeWithTag("photo_reset").performClick()
        compose.onNodeWithTag("photo_scale").assertTextContains("100", substring = true)
        compose.onNodeWithTag("photo_viewer_image").performTouchInput {
            pinch(start0 = Offset(centerX - 30f, centerY), end0 = Offset(centerX - 100f, centerY),
                start1 = Offset(centerX + 30f, centerY), end1 = Offset(centerX + 100f, centerY))
        }
        val percent = compose.onNodeWithTag("photo_scale").fetchSemanticsNode().config[SemanticsProperties.Text].first().text.removeSuffix("%").toInt()
        assertTrue(percent > 100)
        compose.onNodeWithTag("photo_close").performClick()
        compose.onNodeWithTag("photo_viewer").assertDoesNotExist()
        assertEquals(0, vm.state.value.stored!!.learning.session!!.cursor)
    }
    @Test fun lessonPhotoOpensThePhotoReadingFlowWithoutRatingTheCard() {
        launch()
        val sign = vm.state.value.catalog!!.signs.first { it.id == vm.state.value.stored!!.learning.target().signId }
        compose.onNodeWithTag("read_lesson_photo").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(sign.imagePath, selectedLessonPhoto) }
        assertEquals(0, vm.state.value.stored!!.learning.session!!.cursor)
        assertTrue(vm.state.value.stored!!.learning.progress.isEmpty())
    }
    @Test fun travelTipsAndRelatedComparisonsJumpAndReturnWithoutChangingTarget() {
        launch(seed = { catalog ->
            val first = catalog.comparisons.first().ids.first()
            val ids = listOf(first) + catalog.signs.map { it.id }.filter { it != first }
            StoredLearning(learning = LearningSnapshot(session = LearningSession("details", SignScope.ALL, ids, LearningMode.LEARN)))
        })
        val target = vm.state.value.stored!!.learning.target()
        compose.onNodeWithTag("compare_jump").performScrollTo().performClick()
        compose.onNodeWithTag("comparison_section").assertIsDisplayed()
        compose.onNodeWithTag("detail_return").performClick()
        compose.onNodeWithTag("travel_tip_jump").performClick()
        compose.onNodeWithTag("travel_tip_section").assertIsDisplayed()
        assertEquals(target, vm.state.value.stored!!.learning.target())
    }
    @Test fun resultCountsAndLastAnswerUndoUseActualSavedAnswers() {
        launch(seed = { catalog ->
            val ids = catalog.signs.take(3).map { it.id }
            val progress = ReviewProgress(1, java.time.Instant.now().plusSeconds(86400), Rating.KNOWN, 1)
            val session = LearningSession("result", SignScope.ALL, ids.take(2), LearningMode.LEARN, 2,
                listOf(LearningAnswer(ids[0], Rating.KNOWN), LearningAnswer(ids[1], Rating.REVIEW_AGAIN)), setOf(ids[2]),
                UndoSnapshot(ids[1], null, 1), SessionStatus.RESULT)
            StoredLearning(learning = LearningSnapshot(mapOf(ids[0] to progress, ids[1] to progress.copy(streak = 0, last = Rating.REVIEW_AGAIN)), session))
        })
        compose.onNodeWithTag("result_known").assertTextContains("1", substring = true)
        compose.onNodeWithTag("result_review").assertTextContains("1", substring = true)
        compose.onNodeWithTag("result_skipped").assertTextContains("1", substring = true)
        compose.onNodeWithTag("result_undo").performClick()
        compose.waitUntil(10_000) { vm.state.value.stored!!.learning.session!!.status == SessionStatus.ACTIVE }
        assertEquals(1, vm.state.value.stored!!.learning.session!!.cursor)
        assertEquals(1, vm.state.value.stored!!.learning.progress.size)
        compose.onNodeWithTag("rating_KNOWN").performClick()
        compose.waitUntil(10_000) { vm.state.value.stored!!.learning.session!!.status == SessionStatus.RESULT }
        compose.onNodeWithTag("result_next").performClick()
        compose.waitUntil(10_000) { vm.state.value.stored!!.learning.session!!.status == SessionStatus.ACTIVE }
        assertEquals(100, vm.state.value.stored!!.learning.session!!.ids.size)
        assertEquals(2, vm.state.value.stored!!.learning.progress.size)
    }
    @Test fun retiredCurrentWordIsRemovedBeforeRestoringTheLesson() {
        launch(seed = { catalog ->
            val ids = catalog.signs.take(3).map { it.id }
            val progress = ReviewProgress(1, java.time.Instant.now().plusSeconds(86400), Rating.KNOWN, 1)
            val session = LearningSession("retired", SignScope.ALL, listOf(ids[0], "retired", ids[2]), LearningMode.LEARN, 1,
                listOf(LearningAnswer(ids[0], Rating.KNOWN)), undo = UndoSnapshot(ids[0], null, 0))
            StoredLearning(learning = LearningSnapshot(mapOf(ids[0] to progress, "retired" to progress), session))
        })
        val snapshot = vm.state.value.stored!!.learning
        assertEquals(100, snapshot.session!!.ids.size)
        assertEquals(1, snapshot.session!!.cursor)
        assertFalse("retired" in snapshot.progress)
        assertFalse("retired" in snapshot.session!!.ids)
        val sign = vm.state.value.catalog!!.signs.first { it.id == snapshot.target().signId }
        compose.onNodeWithTag("lesson_word").assertTextEquals(sign.ko)
    }
    @Test fun verticalScrollRevealsMeaningWithoutRatingAndHorizontalSwipeSavesOnce() {
        launch()
        compose.onNodeWithTag("scope_count").assertTextContains("100", substring = true)
        compose.onNodeWithTag("lesson_scroll").performTouchInput { swipeUp() }
        compose.waitForIdle()
        assertEquals(0, vm.state.value.stored!!.learning.session!!.cursor)
        compose.onNodeWithTag("lesson_meaning").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("lesson_scroll").performTouchInput { swipeRight() }
        compose.waitUntil(10_000) { vm.state.value.stored!!.learning.session!!.cursor == 1 }
        assertEquals(1, vm.state.value.stored!!.learning.progress.size)
        assertEquals(Rating.KNOWN, vm.state.value.stored!!.learning.progress.values.single().last)
    }
    @Test fun reverseLayoutMovesButtonsAndReversesOnlySwipeDirection() {
        launch(RatingLayout.KNOWN_LEFT)
        val known = compose.onNodeWithTag("rating_KNOWN").fetchSemanticsNode().boundsInRoot
        val review = compose.onNodeWithTag("rating_REVIEW_AGAIN").fetchSemanticsNode().boundsInRoot
        assertTrue(known.left < review.left)
        compose.onNodeWithTag("lesson_scroll").performTouchInput { swipeRight() }
        compose.waitUntil(10_000) { vm.state.value.stored!!.learning.session!!.cursor == 1 }
        assertEquals(Rating.REVIEW_AGAIN, vm.state.value.stored!!.learning.progress.values.single().last)
    }
    @Test fun unavailablePhotoCanBeSkippedWithoutAnAnswer() {
        launch(badPhoto = true)
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("skip_photo")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("skip_photo").performTouchInput { swipeRight() }
        compose.waitForIdle()
        assertTrue(vm.state.value.stored!!.learning.progress.isEmpty())
        compose.onNodeWithTag("skip_photo").performClick()
        compose.waitUntil(10_000) { vm.state.value.stored!!.learning.session!!.excluded.size == 1 }
        assertEquals(99, vm.state.value.stored!!.learning.session!!.ids.size)
        assertTrue(vm.state.value.stored!!.learning.progress.isEmpty())
    }
    @Test fun sixLanguagesKeepTheSameKoreanTargetAndTranslateItsMeaning() {
        launch()
        val snapshot = vm.state.value
        val target = snapshot.stored!!.learning.target()
        val sign = snapshot.catalog!!.signs.first { it.id == target.signId }
        for (locale in AppLanguage.entries) {
            compose.onNodeWithTag("lesson_language_menu").performClick()
            compose.onNodeWithTag("language_${locale.code}").performClick()
            compose.waitUntil(5_000) { homeLanguage() == locale }
            compose.onNodeWithTag("lesson_word").assertTextEquals(sign.ko)
            compose.onNodeWithTag("lesson_meaning").assertTextEquals(sign.localized(locale).meaning)
            compose.onNodeWithTag("lesson_meaning").performScrollTo()
            referenceShot("reference-lesson-${locale.code}")
            assertEquals(target, vm.state.value.stored!!.learning.target())
        }
    }
    private fun referenceShot(name: String) {
        val directory = File(context.getExternalFilesDir(null), "reference-ui-evidence").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }
    private fun homeLanguage(): AppLanguage = AppLanguage.entries.first { it.code == selectedLanguage }

    @Test fun pronunciationButtonIsAvailableAndDoesNotRateOrAdvanceTheLesson() {
        launch()
        val stored = vm.state.value.stored!!.learning
        val target = stored.target()
        val sign = vm.state.value.catalog!!.signs.first { it.id == target.signId }
        compose.onNodeWithTag("play_pronunciation").performScrollTo().assertIsDisplayed()
        val button = compose.onNodeWithTag("play_pronunciation").fetchSemanticsNode().boundsInRoot
        assertTrue(button.width > 0f && button.height > 0f)
        InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot().let { bitmap ->
            context.cacheDir.resolve("phase8-pronunciation.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }
        compose.onNodeWithTag("play_pronunciation").performClick()
        compose.waitUntil(15_000) { !audio.state.value.playing && audio.state.value.signId == sign.id }
        assertEquals(target, vm.state.value.stored!!.learning.target())
        assertEquals(stored.progress, vm.state.value.stored!!.learning.progress)
    }
    @Test fun failedLanguageSaveIsVisibleWithoutChangingTheLearningCard() {
        launch()
        val target = vm.state.value.stored!!.learning.target()
        failLanguageSave = true
        compose.onNodeWithTag("lesson_language_menu").performClick()
        compose.onNodeWithTag("language_en").performClick()
        compose.waitUntil(5_000) { homeVm.state.value.error != null }
        compose.onNodeWithTag("language_save_error").assertExists()
        assertEquals(AppLanguage.KO, homeVm.state.value.snapshot!!.language)
        assertEquals(target, vm.state.value.stored!!.learning.target())
    }
    @Test fun topicPickerHasSevenChoicesAndRestartPreservesPastProgress() {
        launch()
        compose.onNodeWithTag("rating_KNOWN").performClick()
        compose.waitUntil(10_000) { vm.state.value.stored!!.learning.session!!.cursor == 1 }
        compose.runOnIdle { vm.picker() }
        compose.waitUntil(10_000) { !vm.state.value.showLesson && !vm.state.value.saving }
        for (scope in SignScope.entries) {
            compose.onNodeWithTag("learn_picker").performScrollToNode(hasTestTag("learn_scope_${scope.name}"))
            compose.onNodeWithTag("learn_scope_${scope.name}").assertExists()
        }
        compose.onNodeWithTag("learn_picker").performScrollToNode(hasTestTag("learn_scope_FOOD"))
        compose.onNodeWithTag("learn_scope_FOOD").performClick()
        compose.onNodeWithTag("study_start").performClick()
        compose.waitUntil(10_000) { vm.state.value.resumeChoice != null }
        compose.onNodeWithText("선택한 종류로 새로 시작").performClick()
        compose.waitUntil(10_000) { vm.state.value.stored!!.learning.session!!.scope == SignScope.FOOD && !vm.state.value.saving }
        compose.onNodeWithTag("scope_count").assertTextContains("23", substring = true)
        assertEquals(1, vm.state.value.stored!!.learning.progress.size)
    }

    @Test fun oneHundredSignSessionReachesResultsAndCanResumeAfterInterruption() {
        launch()
        assertEquals(100, vm.state.value.stored!!.learning.session!!.ids.size)
        repeat(100) { index ->
            compose.onNodeWithTag("rating_KNOWN").performClick()
            compose.waitUntil(20_000) {
                val stored = vm.state.value.stored ?: return@waitUntil false
                !vm.state.value.saving && if (index == 99) stored.learning.session?.status == SessionStatus.RESULT
                else stored.learning.session?.cursor == index + 1
            }
        }
        assertEquals(100, vm.state.value.stored!!.learning.progress.size)
        compose.onNodeWithTag("result_known").assertTextContains("100", substring = true)
        compose.onNodeWithTag("result_quiz").performScrollTo().performClick()
        assertTrue("Result quiz action was not forwarded", quizRequested.get())

        compose.onNodeWithTag("result_next").performClick()
        compose.waitUntil(10_000) { !vm.state.value.saving && vm.state.value.stored?.learning?.session?.status == SessionStatus.ACTIVE }
        compose.onNodeWithTag("rating_KNOWN").performClick()
        compose.waitUntil(10_000) { !vm.state.value.saving && vm.state.value.stored?.learning?.session?.cursor == 1 }
        compose.runOnIdle { vm.picker() }
        compose.waitUntil(10_000) { !vm.state.value.showLesson && !vm.state.value.saving }
        compose.runOnIdle { vm.open(SignScope.ALL) }
        compose.waitUntil(10_000) { vm.state.value.resumeChoice == SignScope.ALL }
        compose.runOnIdle { vm.resume() }
        compose.waitUntil(10_000) { vm.state.value.showLesson && !vm.state.value.saving }
        assertEquals(1, vm.state.value.stored!!.learning.session!!.cursor)
        assertEquals(100, vm.state.value.stored!!.learning.progress.size)
    }
}
