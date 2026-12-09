package com.koni.core

import kotlinx.coroutines.flow.Flow

enum class RatingLayout { REVIEW_LEFT, KNOWN_LEFT }

data class StoredLearning(
    val epoch: Long = 0,
    val learning: LearningSnapshot = LearningSnapshot(),
    val onboarded: Boolean = false,
    val selectedScope: SignScope = SignScope.ALL,
    val ratingLayout: RatingLayout = RatingLayout.REVIEW_LEFT,
) {
    init { require(epoch >= 0) }
    fun detached(): StoredLearning = copy(learning = learning.detached())
}

fun LearningSnapshot.detached(): LearningSnapshot = copy(
    progress = progress.toMap(),
    session = session?.let { it.copy(ids = it.ids.toList(), answers = it.answers.toList(), excluded = it.excluded.toSet()) },
)

/** Created once per user action. Retrying must reuse this entire command, including its timestamps. */
data class LearningCommit(
    val operationId: String,
    val expectedEpoch: Long,
    val expectedRevision: Long,
    val expectedSessionId: String?,
    val updated: StoredLearning,
    val reset: Boolean = false,
) {
    fun detached(): LearningCommit = copy(updated = updated.detached())
    fun valid(): Boolean = operationId.isNotBlank() && operationId.length <= 128 &&
        (expectedSessionId == null || expectedSessionId.isNotBlank()) &&
        expectedEpoch >= 0 && expectedRevision >= 0 &&
        expectedRevision < Long.MAX_VALUE && updated.learning.revision == expectedRevision + 1 &&
        if (reset) expectedEpoch < Long.MAX_VALUE && updated.epoch == expectedEpoch + 1 &&
            updated.learning == LearningSnapshot(revision = updated.learning.revision)
        else updated.epoch == expectedEpoch
}

data class CommitReceipt(val operationId: String, val epoch: Long, val revision: Long)
enum class StorageError { UNAVAILABLE, CORRUPT }
class LearningReadFailed(val error: StorageError) : IllegalStateException("Learning state is unreadable")
sealed interface CommitResult {
    data class Applied(val receipt: CommitReceipt) : CommitResult
    data class AlreadyApplied(val receipt: CommitReceipt) : CommitResult
    data object Conflict : CommitResult
    data object InvalidCommand : CommitResult
    data class Failed(val error: StorageError) : CommitResult
}

interface LearningStore {
    suspend fun snapshot(): StoredLearning
    suspend fun commit(command: LearningCommit): CommitResult
    /** Explicit user-confirmed recovery path for an unreadable learning snapshot. */
    suspend fun recoverReset(): StoredLearning = throw LearningReadFailed(StorageError.CORRUPT)
    fun observe(): Flow<StoredLearning>
}

/** Pure command preparation; neither retries nor conflicts recalculate a transition. */
class PrepareLearningCommit(private val ids: IdSource) {
    fun change(before: StoredLearning, updated: StoredLearning): LearningCommit = LearningCommit(
        ids.nextId(), before.epoch, before.learning.revision, before.learning.session?.id,
        updated.copy(learning = updated.learning.copy(revision = Math.addExact(before.learning.revision, 1))).detached(),
    ).also { require(it.valid()) }

    fun reset(before: StoredLearning): LearningCommit = LearningCommit(
        ids.nextId(), before.epoch, before.learning.revision, before.learning.session?.id,
        before.copy(epoch = Math.addExact(before.epoch, 1), learning = LearningSnapshot(revision = Math.addExact(before.learning.revision, 1))),
        reset = true,
    )
}
