package com.koni.app.ui

import com.koni.core.*
import com.koni.testkit.*
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class QuizViewModelTest {
    private suspend fun TestScope.model(n: Int = 4, test: suspend (QuizViewModel, InMemoryQuizStore, InMemoryLearningStore, CatalogPort, QuizRules) -> Unit) {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val signs = List(10) { Sign("s$it", "단어$it", "shops", false, "", "photo.jpg", true,
                mapOf(AppLanguage.EN to SignTranslation("Meaning", "Context", "Tip")), quiz = "[빈칸]에서 물건을 샀어요.") }
            val data = SignCatalog(signs, signs.take(7).map { it.id }, emptyMap())
            val catalog = CatalogPort { data }
            val learning = InMemoryLearningStore(StoredLearning(learning = LearningSnapshot(progress = signs.take(n).associate {
                it.id to ReviewProgress(1, Instant.EPOCH, Rating.KNOWN, 1) })))
            val quiz = InMemoryQuizStore(learning = learning)
            val ids = SequenceIdSource("quiz-vm"); val rules = QuizRules(RandomSource { 0 }, ids)
            val vm = QuizViewModel(quiz, learning, catalog, rules, PrepareQuizCommit(ids), Dispatchers.Main)
            advanceUntilIdle(); test(vm, quiz, learning, catalog, rules)
        } finally { Dispatchers.resetMain() }
    }
    @Test fun insufficientPoolCannotStart() = runTest { model(1) { vm, quiz, _, _, _ ->
        vm.start(); advanceUntilIdle(); assertNull(quiz.snapshot().session); assertEquals(1, vm.state.value.eligible)
    } }
    @Test fun failedAnswerRetryDoesNotChangeOrUnlockTheQuestion() = runTest { model { vm, quiz, learning, _, _ ->
        val learningBefore = learning.snapshot()
        vm.start(); advanceUntilIdle()
        val initial = quiz.snapshot(); val q = initial.session!!.questions[0]
        quiz.fault = CommitFault.AFTER_COMMIT
        vm.answer(q.signId); vm.answer(q.options.first()); advanceUntilIdle()
        assertTrue(vm.state.value.stored!!.session!!.answers.isEmpty())
        assertNotNull(vm.state.value.error)
        vm.retry(); advanceUntilIdle()
        assertEquals(1, quiz.snapshot().session!!.answers.size)
        assertEquals(q.signId, quiz.snapshot().session!!.answers[0].choice)
        assertEquals(learningBefore, learning.snapshot())
    } }
    @Test fun restoredAnsweredQuestionCannotAnswerAgainAndRetryUsesOnlyWrongIds() = runTest { model { vm, quiz, learning, catalog, rules ->
        vm.start(); advanceUntilIdle()
        while (quiz.snapshot().session!!.status == QuizStatus.ACTIVE) {
            val q = quiz.snapshot().session!!.let { it.questions[it.index] }
            vm.answer(q.options.first { it != q.signId }); advanceUntilIdle()
            vm.next(); advanceUntilIdle()
        }
        val result = quiz.snapshot().session!!
        vm.retryWrong(); advanceUntilIdle()
        assertEquals(result.wrongIds.toSet(), quiz.snapshot().session!!.questions.map { it.signId }.toSet())
        val q = quiz.snapshot().session!!.questions[0]
        vm.answer(q.signId); advanceUntilIdle()
        val restored = QuizViewModel(quiz, learning, catalog, rules, PrepareQuizCommit(SequenceIdSource("restore")), Dispatchers.Main)
        advanceUntilIdle(); restored.answer(q.options.first { it != q.signId }); advanceUntilIdle()
        assertEquals(q.signId, restored.state.value.stored!!.session!!.answers[0].choice)
    } }
    @Test fun resetRacingWithAnAcceptedAnswerCannotRestoreOldQuiz() = runTest { model { vm, quiz, learning, _, _ ->
        vm.start(); advanceUntilIdle()
        vm.answer(quiz.snapshot().session!!.questions[0].signId)
        learning.commit(PrepareLearningCommit(SequenceIdSource("reset")).reset(learning.snapshot()))
        advanceUntilIdle()
        assertNull(quiz.snapshot().session)
        assertEquals("conflict", vm.state.value.error)
    } }
    @Test fun dismissingResetConflictRefreshesTheEligiblePoolInsteadOfShowingOldLearningCount() = runTest { model { vm, quiz, learning, _, _ ->
        vm.start(); advanceUntilIdle()
        vm.answer(quiz.snapshot().session!!.questions[0].signId)
        learning.commit(PrepareLearningCommit(SequenceIdSource("reset-pool")).reset(learning.snapshot()))
        advanceUntilIdle(); vm.cancelFailed(); advanceUntilIdle()
        assertNull(vm.state.value.stored!!.session)
        assertNull(vm.state.value.error)
        assertEquals(0, vm.state.value.eligible)
        vm.start(); advanceUntilIdle(); assertNull(quiz.snapshot().session)
    } }
}
