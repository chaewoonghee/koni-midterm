package com.koni.testkit

import com.koni.core.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class LearningStoreTest {
    @Test fun preparationUsesOneStorageRevisionForSeveralPureTransitions() {
        val ids = object : IdSource { override fun nextId() = "combined" }
        val before = StoredLearning(learning = LearningSnapshot(revision = 7))
        val command = PrepareLearningCommit(ids).change(before, before.copy(learning = before.learning.copy(revision = 9)))
        assertEquals(8L, command.updated.learning.revision)
    }
    @Test fun blankExpectedSessionIsInvalidRatherThanAConflict() = runTest {
        val store = InMemoryLearningStore()
        assertEquals(CommitResult.InvalidCommand, store.commit(command().copy(expectedSessionId = " ")))
    }
    @Test fun sharedDurableStoreContract() = runTest {
        val store = InMemoryLearningStore()
        LearningStoreContract.verify(store, { store.fault = CommitFault.BEFORE_WRITE }, { store.fault = CommitFault.AFTER_COMMIT })
    }
    private fun command(id: String = "one", before: StoredLearning = StoredLearning()) = LearningCommit(
        id, before.epoch, before.learning.revision, before.learning.session?.id,
        before.copy(onboarded = true, learning = before.learning.copy(revision = before.learning.revision + 1)),
    )

    @Test fun duplicateReturnsReceiptAndConflictingPayloadIsRejected() = runTest {
        val store = InMemoryLearningStore()
        val command = command()
        val result = store.commit(command) as CommitResult.Applied
        assertEquals(CommitResult.AlreadyApplied(result.receipt), store.commit(command))
        assertEquals(CommitResult.InvalidCommand, store.commit(command.copy(updated = command.updated.copy(selectedScope = SignScope.FOOD))))
        assertEquals(1, store.snapshot().learning.revision)
    }
    @Test fun responseLostRetriesSameCommandExactlyOnce() = runTest {
        val store = InMemoryLearningStore().apply { fault = CommitFault.AFTER_COMMIT }
        assertTrue(store.commit(command()) is CommitResult.Failed)
        assertTrue(store.commit(command()) is CommitResult.AlreadyApplied)
        assertEquals(1, store.snapshot().learning.revision)
    }
    @Test fun failureBeforeCommitDoesNotAdvanceAndCanRetry() = runTest {
        val store = InMemoryLearningStore().apply { fault = CommitFault.BEFORE_WRITE }
        assertTrue(store.commit(command()) is CommitResult.Failed)
        assertEquals(StoredLearning(), store.snapshot())
        assertTrue(store.commit(command()) is CommitResult.Applied)
    }
    @Test fun fastDuplicateWithDifferentOperationCannotAdvanceTwice() = runTest {
        val store = InMemoryLearningStore()
        assertTrue(store.commit(command()) is CommitResult.Applied)
        assertEquals(CommitResult.Conflict, store.commit(command("two")))
    }
    @Test fun resetInvalidatesOldCommandsAndRestoresAllLearningSettings() = runTest {
        val initial = StoredLearning(onboarded = true, selectedScope = SignScope.FOOD, ratingLayout = RatingLayout.KNOWN_LEFT)
        val store = InMemoryLearningStore(initial)
        val prepare = PrepareLearningCommit(object : IdSource { override fun nextId() = "reset" })
        assertTrue(store.commit(prepare.reset(initial)) is CommitResult.Applied)
        assertEquals(StoredLearning(epoch = 1, learning = LearningSnapshot(revision = 1)), store.snapshot())
        assertEquals(CommitResult.Conflict, store.commit(command(before = initial)))
    }
    @Test fun invalidRevisionOrSessionDoesNotWrite() = runTest {
        val store = InMemoryLearningStore()
        assertEquals(CommitResult.InvalidCommand, store.commit(command().copy(updated = StoredLearning())))
        assertEquals(CommitResult.Conflict, store.commit(command().copy(expectedSessionId = "stale")))
        assertEquals(StoredLearning(), store.snapshot())
    }
}
