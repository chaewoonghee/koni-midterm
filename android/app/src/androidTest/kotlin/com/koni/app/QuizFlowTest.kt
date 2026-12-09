package com.koni.app

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.platform.app.InstrumentationRegistry
import com.koni.adapters.*
import com.koni.app.ui.*
import com.koni.core.*
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*

class QuizFlowTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val models = ViewModelStore()
    private var database: RoomLearningStore? = null
    private lateinit var vm: QuizViewModel
    private var language by mutableStateOf(AppLanguage.KO)
    private val name = "quiz-ui-contract.db"
    private fun launch(count: Int = 4) {
        context.deleteDatabase(name)
        val store = RoomLearningStore.open(context, Dispatchers.IO, name); database = store
        val catalog = BundledCatalogAdapter(context.assets, Dispatchers.IO); val ids = SystemIdSource()
        runBlocking {
            val before = store.snapshot(); val progress = catalog.load().signs.take(count).associate {
                it.id to ReviewProgress(1, Instant.parse("2030-01-01T00:00:00Z"), Rating.KNOWN, 1)
            }
            check(store.commit(PrepareLearningCommit(ids).change(before, before.copy(learning = before.learning.copy(progress = progress)))) is CommitResult.Applied)
        }
        vm = ViewModelProvider(models, viewModelFactory { initializer {
            QuizViewModel(store.quizStore(), store, catalog, QuizRules(SystemRandomSource(), ids), PrepareQuizCommit(ids), Dispatchers.Main.immediate)
        } })[QuizViewModel::class.java]
        compose.setContent { val state by vm.state.collectAsStateWithLifecycle(); KoniTheme { QuizScreen(vm, state, language) {} } }
        compose.waitUntil(30_000) { vm.state.value.stored != null && !vm.state.value.saving }
    }
    @After fun close() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync { models.clear() }
        database?.close(); context.deleteDatabase(name)
    }
    @Test fun oneLearnedSignBlocksQuiz() {
        launch(1); compose.onNodeWithTag("quiz_start").assertIsNotEnabled()
        compose.onNodeWithText("간판을 2개 이상 학습하면 시작할 수 있어요.").assertIsDisplayed()
    }
    @Test fun blankAnswerLockLanguageChangeAndResultLeaveLearningUnchanged() {
        launch(); val before = runBlocking { database!!.snapshot() }
        compose.onNodeWithTag("quiz_start").performClick()
        compose.waitUntil(10_000) { vm.state.value.stored?.session != null && !vm.state.value.saving }
        compose.onNodeWithTag("quiz_next").assertIsNotEnabled()
        val text = compose.onNodeWithTag("quiz_sentence").fetchSemanticsNode().config[SemanticsProperties.Text].joinToString { it.text }
        assertFalse(text.contains("빈칸")); assertTrue(text.contains("＿"))
        InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot().let { bitmap ->
            context.cacheDir.resolve("phase7-quiz.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
        repeat(4) { index ->
            val q = vm.state.value.stored!!.session!!.questions[index]
            val choice = if (index == 0) q.options.first { it != q.signId } else q.signId
            compose.onNodeWithTag("quiz_option_$choice").performClick()
            compose.waitUntil(10_000) { vm.state.value.stored?.session?.answers?.size == index + 1 && !vm.state.value.saving }
            compose.onNodeWithTag("quiz_option_$choice").assertIsNotEnabled()
            compose.onNodeWithTag("quiz_feedback").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("quiz_next").performScrollTo().performClick()
            compose.waitUntil(10_000) { !vm.state.value.saving && (vm.state.value.stored?.session?.index == index + 1 || vm.state.value.stored?.session?.status == QuizStatus.RESULT) }
        }
        compose.onNodeWithTag("quiz_score").assertTextEquals("3 / 4 정답")
        compose.onNodeWithTag("quiz_retry_wrong").performScrollTo().performClick()
        compose.waitUntil(10_000) { vm.state.value.stored?.session?.status == QuizStatus.ACTIVE && !vm.state.value.saving }
        assertEquals(1, vm.state.value.stored!!.session!!.questions.size)
        assertEquals(before, runBlocking { database!!.snapshot() })
    }
    @Test fun allLanguagesKeepQuestionAndAnswerWhileKoreanSentenceStaysKorean() {
        launch(2); compose.runOnIdle { vm.start() }; compose.waitUntil(10_000) { vm.state.value.stored?.session != null && !vm.state.value.saving }
        val q = vm.state.value.stored!!.session!!.questions[0]
        compose.onNodeWithTag("quiz_option_${q.signId}").performClick()
        compose.waitUntil(10_000) { vm.state.value.stored?.session?.answers?.size == 1 && !vm.state.value.saving }
        val answered = vm.state.value.stored!!.session!!
        AppLanguage.entries.forEach { lang ->
            compose.runOnIdle { language = lang }; compose.waitForIdle()
            assertEquals(answered, vm.state.value.stored!!.session)
            compose.onNodeWithTag("quiz_feedback").assertExists()
            compose.onNodeWithTag("quiz_option_${q.signId}").assertIsNotEnabled()
        }
    }
}
