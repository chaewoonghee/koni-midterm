package com.koni.app.ui

import androidx.lifecycle.SavedStateHandle
import com.koni.core.*
import com.koni.testkit.*
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LearningViewModelTest {
    @Test fun corruptSnapshotShowsRecoveryChoiceAndExplicitResetReloadsSafely() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val signs = List(100) { Sign("s$it", "간판$it", if (it < 23) "food" else "shops", it < 16, "reading", "photo.jpg", true,
                mapOf(AppLanguage.EN to SignTranslation("Meaning", "Context", "Tip"))) }
            val catalog = SignCatalog(signs, signs.take(7).map { it.id }, emptyMap())
            val backing = InMemoryLearningStore(StoredLearning(onboarded = true,
                learning = LearningSnapshot(mapOf("s0" to ReviewProgress(1, Instant.parse("2026-10-23T00:00:00Z"), Rating.KNOWN, 1)))))
            var corrupt = true
            val store = object : LearningStore {
                override suspend fun snapshot(): StoredLearning {
                    if (corrupt) throw LearningReadFailed(StorageError.CORRUPT)
                    return backing.snapshot()
                }
                override suspend fun commit(command: LearningCommit): CommitResult = backing.commit(command)
                override suspend fun recoverReset(): StoredLearning { corrupt = false; return backing.recoverReset() }
                override fun observe() = backing.observe()
            }
            val ids = SequenceIdSource()
            val vm = LearningViewModel(store, LearningRules(MutableClock(Instant.parse("2026-10-21T01:00:00Z")), ids),
                PrepareLearningCommit(ids), CatalogPort { catalog }, Dispatchers.Main, SavedStateHandle())
            advanceUntilIdle()
            assertEquals("corrupt_learning", vm.state.value.error)
            assertNotNull("Catalog copy must be available to render localized recovery actions", vm.state.value.catalog)
            vm.recoverCorruptLearning(); advanceUntilIdle()
            assertNull(vm.state.value.error)
            assertTrue(vm.state.value.stored!!.learning.progress.isEmpty())
            assertFalse(vm.state.value.stored!!.onboarded)
        } finally { Dispatchers.resetMain() }
    }
    private suspend fun TestScope.model(ready: Boolean = true, initial: StoredLearning = StoredLearning(), restoring: Boolean = false,
        test: suspend (LearningViewModel, InMemoryLearningStore, MutableClock) -> Unit) {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val signs = List(100) { Sign("s$it", "간판$it", if (it < 23) "food" else "shops", it < 16, "reading", "photo.jpg", true,
                mapOf(AppLanguage.EN to SignTranslation("Meaning", "Context", "Tip"))) }
            val catalog = SignCatalog(signs, signs.take(7).map { it.id }, emptyMap())
            val store = InMemoryLearningStore(initial)
            val clock = MutableClock(Instant.parse("2026-10-21T01:00:00Z"))
            val ids = SequenceIdSource()
            val vm = LearningViewModel(store, LearningRules(clock, ids), PrepareLearningCommit(ids), CatalogPort { catalog }, Dispatchers.Main, SavedStateHandle(mapOf("lesson" to restoring)))
            if (ready) advanceUntilIdle()
            test(vm, store, clock)
        } finally { Dispatchers.resetMain() }
    }
    @Test fun closeSaveFailureKeepsTheLessonAndRetryStillClosesIt() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        vm.rate(vm.state.value.stored!!.learning.target(), Rating.KNOWN); advanceUntilIdle()
        store.fault = CommitFault.BEFORE_WRITE
        vm.picker(); advanceUntilIdle()
        assertTrue(vm.state.value.showLesson)
        assertEquals(SessionStatus.ACTIVE, store.snapshot().learning.session!!.status)
        vm.retry(); advanceUntilIdle()
        assertFalse(vm.state.value.showLesson)
        assertEquals(SessionStatus.PAUSED, store.snapshot().learning.session!!.status)
        vm.open(SignScope.ALL); advanceUntilIdle(); vm.resume(); advanceUntilIdle()
        assertEquals(1, store.snapshot().learning.session!!.cursor)
    } }
    @Test fun backgroundAfterAcceptedRatingPausesOnceAndForegroundResumesTheSameCard() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        vm.rate(vm.state.value.stored!!.learning.target(), Rating.KNOWN)
        vm.background(); advanceUntilIdle()
        assertEquals(SessionStatus.PAUSED, store.snapshot().learning.session!!.status)
        assertEquals(1, store.snapshot().learning.session!!.cursor)
        vm.foreground(); advanceUntilIdle()
        assertEquals(SessionStatus.ACTIVE, store.snapshot().learning.session!!.status)
        assertEquals("s1", store.snapshot().learning.target().signId)
        assertEquals(1L, store.snapshot().learning.progress.getValue("s0").count)
    } }
    @Test fun repeatedExternalActivityReturnsAndPickerNavigationDoNotProduceSpuriousConflict() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        vm.rate(vm.state.value.stored!!.learning.target(), Rating.KNOWN); advanceUntilIdle()
        repeat(10) {
            val target = store.snapshot().learning.target()
            vm.background(); vm.foreground(); vm.picker(); advanceUntilIdle()
            assertNull(vm.state.value.error)
            assertFalse(vm.state.value.showLesson)
            vm.open(SignScope.ALL); advanceUntilIdle()
            if (vm.state.value.resumeChoice != null) vm.resume()
            advanceUntilIdle()
            assertNull(vm.state.value.error)
            assertEquals(target.signId, store.snapshot().learning.target().signId)
        }
    } }
    @Test fun cancellingLostPauseResponseAfterForegroundResumesTheVisibleLesson() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        store.fault = CommitFault.AFTER_COMMIT
        vm.background(); advanceUntilIdle()
        assertEquals(SessionStatus.PAUSED, store.snapshot().learning.session!!.status)
        vm.foreground(); advanceUntilIdle()
        vm.cancelFailed(); advanceUntilIdle()
        assertNull(vm.state.value.error)
        assertTrue(vm.state.value.showLesson)
        assertEquals(SessionStatus.ACTIVE, store.snapshot().learning.session!!.status)
    } }
    @Test fun restoredLegacySessionExpandsAndRetainsUndoAndAnsweredPrefix() = runTest {
        val progress = ReviewProgress(1, Instant.parse("2026-10-22T01:00:00Z"), Rating.KNOWN, 1)
        val session = LearningSession("legacy", SignScope.ALL, List(10) { "s$it" }, LearningMode.LEARN, 2,
            listOf(LearningAnswer("s0", Rating.KNOWN), LearningAnswer("s1", Rating.KNOWN)), undo = UndoSnapshot("s1", null, 1))
        model(initial = StoredLearning(learning = LearningSnapshot(mapOf("s0" to progress, "s1" to progress), session)), restoring = true) { vm, store, _ ->
            assertTrue(vm.state.value.showLesson)
            assertEquals(100, store.snapshot().learning.session!!.ids.size)
            assertEquals(2, store.snapshot().learning.session!!.cursor)
            vm.undo(); advanceUntilIdle()
            assertEquals("s1", store.snapshot().learning.target().signId)
            assertEquals(setOf("s0"), store.snapshot().learning.progress.keys)
        }
    }
    @Test fun completedRoundCanStartPracticeWithoutErasingProgress() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        repeat(100) { vm.rate(vm.state.value.stored!!.learning.target(), Rating.KNOWN); advanceUntilIdle() }
        vm.nextRound(); advanceUntilIdle()
        assertEquals(LearningMode.PRACTICE, store.snapshot().learning.session!!.mode)
        assertEquals(0, store.snapshot().learning.session!!.cursor)
        assertEquals(100, store.snapshot().learning.progress.size)
    } }
    @Test fun homeEntryRequestedDuringColdLoadIsNotLost() = runTest { model(ready = false) { vm, _, _ ->
        vm.open(SignScope.FOOD); advanceUntilIdle()
        assertTrue(vm.state.value.showLesson)
        assertEquals(23, vm.state.value.stored!!.learning.session!!.ids.size)
    } }
    @Test fun newHomeEntrySupersedesAnEarlierCloseRequestedDuringLoading() = runTest { model(ready = false) { vm, _, _ ->
        vm.picker(); vm.open(SignScope.FOOD); advanceUntilIdle()
        assertTrue(vm.state.value.showLesson)
        assertEquals(SignScope.FOOD, vm.state.value.stored!!.learning.session!!.scope)
        assertEquals(SessionStatus.ACTIVE, vm.state.value.stored!!.learning.session!!.status)
    } }
    @Test fun allHundredCardsCanBeRatedToTheResult() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        repeat(100) {
            vm.rate(vm.state.value.stored!!.learning.target(), Rating.KNOWN)
            advanceUntilIdle()
            assertEquals(it + 1, store.snapshot().learning.session!!.cursor)
        }
        assertEquals(SessionStatus.RESULT, store.snapshot().learning.session!!.status)
        assertEquals(100, store.snapshot().learning.progress.size)
    } }
    @Test fun cancellingAnUnacknowledgedWriteReloadsTheActuallyCommittedRecord() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        store.fault = CommitFault.AFTER_COMMIT
        vm.rate(vm.state.value.stored!!.learning.target(), Rating.KNOWN); advanceUntilIdle()
        vm.cancelFailed(); advanceUntilIdle()
        assertEquals(1, vm.state.value.stored!!.learning.session!!.cursor)
        assertNull(vm.state.value.error)
    } }
    @Test fun undoCannotUndoANewerAnswerWrittenAfterTheUserPressedIt() = runTest { model { vm, store, clock ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        vm.rate(vm.state.value.stored!!.learning.target(), Rating.KNOWN); advanceUntilIdle()
        vm.undo() // The request is accepted, but its I/O coroutine has not run yet.
        val before = store.snapshot()
        val ids = SequenceIdSource("other-writer")
        val newer = LearningRules(clock, ids).rate(before.learning, before.learning.target(), Rating.KNOWN)
        assertTrue(store.commit(PrepareLearningCommit(ids).change(before, before.copy(learning = newer))) is CommitResult.Applied)
        advanceUntilIdle()
        assertEquals(2, store.snapshot().learning.session!!.cursor)
        assertEquals(2, store.snapshot().learning.progress.size)
        assertEquals("conflict", vm.state.value.error)
    } }
    @Test fun startsWholeScopeWithoutTenCardLimit() = runTest { model { vm, _, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        assertEquals(100, vm.state.value.stored!!.learning.session!!.ids.size)
        vm.open(SignScope.FOOD); advanceUntilIdle()
        assertEquals(23, vm.state.value.stored!!.learning.session!!.ids.size)
        assertTrue(vm.state.value.showLesson)
    } }
    @Test fun failureDoesNotAdvanceAndRetryKeepsOriginalDecisionTime() = runTest { model { vm, store, clock ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        val target = vm.state.value.stored!!.learning.target()
        val decision = clock.instant()
        store.fault = CommitFault.BEFORE_WRITE
        vm.rate(target, Rating.KNOWN); advanceUntilIdle()
        assertEquals(0, vm.state.value.stored!!.learning.session!!.cursor)
        assertNotNull(vm.state.value.error)
        clock.advance(Duration.ofHours(3))
        vm.retry(); advanceUntilIdle()
        assertEquals(1, vm.state.value.stored!!.learning.session!!.cursor)
        assertEquals(decision.plus(Duration.ofDays(1)), store.snapshot().learning.progress.getValue(target.signId).next)
    } }
    @Test fun lostResponseStaysOnCurrentCardUntilSameCommandIsAcknowledged() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        val target = vm.state.value.stored!!.learning.target()
        store.fault = CommitFault.AFTER_COMMIT
        vm.rate(target, Rating.KNOWN); advanceUntilIdle()
        assertEquals(0, vm.state.value.stored!!.learning.session!!.cursor)
        assertEquals(1, store.snapshot().learning.session!!.cursor)
        vm.retry(); advanceUntilIdle()
        assertEquals(1, vm.state.value.stored!!.learning.session!!.cursor)
        assertEquals(1L, store.snapshot().learning.progress.getValue(target.signId).count)
    } }
    @Test fun repeatedOrStaleInputDoesNotRateTheNextCard() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        val target = vm.state.value.stored!!.learning.target()
        vm.rate(target, Rating.KNOWN); vm.rate(target, Rating.KNOWN); advanceUntilIdle()
        vm.rate(target, Rating.KNOWN); advanceUntilIdle()
        assertEquals(1, store.snapshot().learning.session!!.cursor)
        assertEquals(1, store.snapshot().learning.progress.size)
    } }
    @Test fun resetClearsLearningAndPreservesOnboardingScopeAndButtonLayout() = runTest { model(
        initial = StoredLearning(onboarded = true, selectedScope = SignScope.FOOD, ratingLayout = RatingLayout.KNOWN_LEFT)) { vm, store, _ ->
        vm.open(SignScope.FOOD); advanceUntilIdle()
        vm.rate(vm.state.value.stored!!.learning.target(), Rating.KNOWN); advanceUntilIdle()
        val epochBefore = store.snapshot().epoch
        assertTrue(vm.resetLearning())
        val after = store.snapshot()
        assertEquals(epochBefore + 1, after.epoch)
        assertTrue(after.onboarded)
        assertEquals(SignScope.FOOD, after.selectedScope)
        assertEquals(RatingLayout.KNOWN_LEFT, after.ratingLayout)
        assertTrue(after.learning.progress.isEmpty())
        assertNull(after.learning.session)
        assertFalse(vm.state.value.showLesson)
    } }
    @Test fun resetAcknowledgesLostCommitResponseWithoutApplyingTwice() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        vm.rate(vm.state.value.stored!!.learning.target(), Rating.KNOWN); advanceUntilIdle()
        val epochBefore = store.snapshot().epoch
        store.fault = CommitFault.AFTER_COMMIT
        assertTrue(vm.resetLearning())
        assertEquals(epochBefore + 1, store.snapshot().epoch)
        assertTrue(store.snapshot().learning.progress.isEmpty())
        assertNull(store.snapshot().learning.session)
        assertNull(vm.state.value.error)
    } }
    @Test fun skipDoesNotRecordAnIncorrectAnswerAndUndoRestoresJudgment() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        vm.skip(vm.state.value.stored!!.learning.target()); advanceUntilIdle()
        assertTrue(store.snapshot().learning.progress.isEmpty())
        val target = vm.state.value.stored!!.learning.target()
        vm.rate(target, Rating.REVIEW_AGAIN); advanceUntilIdle()
        vm.undo(); advanceUntilIdle()
        assertTrue(store.snapshot().learning.progress.isEmpty())
        assertEquals(target.signId, store.snapshot().learning.target().signId)
    } }
    @Test fun openingExistingProgressRequiresExplicitResumeOrRestart() = runTest { model { vm, store, _ ->
        vm.open(SignScope.ALL); advanceUntilIdle()
        vm.rate(vm.state.value.stored!!.learning.target(), Rating.KNOWN); advanceUntilIdle()
        vm.picker(); advanceUntilIdle(); vm.open(SignScope.ALL); advanceUntilIdle()
        assertEquals(SignScope.ALL, vm.state.value.resumeChoice)
        vm.resume(); advanceUntilIdle()
        assertEquals(1, store.snapshot().learning.session!!.cursor)
        assertTrue(vm.state.value.showLesson)
    } }
}
