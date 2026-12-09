package com.koni.testkit

import com.koni.core.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class CommitFault { NONE, BEFORE_WRITE, AFTER_COMMIT }

class InMemoryLearningStore(initial: StoredLearning = StoredLearning()) : LearningStore {
    private val mutex = Mutex()
    private val state = MutableStateFlow(initial.detached())
    private val receipts = mutableMapOf<String, Pair<LearningCommit, CommitReceipt>>()
    var fault = CommitFault.NONE
    override suspend fun snapshot(): StoredLearning = mutex.withLock { state.value.detached() }
    override fun observe(): Flow<StoredLearning> = state.map { it.detached() }
    override suspend fun recoverReset(): StoredLearning = mutex.withLock {
        val old = state.value
        StoredLearning(epoch = Math.addExact(old.epoch, 1), learning = LearningSnapshot(revision = Math.addExact(old.learning.revision, 1)))
            .also { state.value = it }
    }
    override suspend fun commit(command: LearningCommit): CommitResult = mutex.withLock {
        val frozen = command.detached()
        if (!frozen.valid()) return@withLock CommitResult.InvalidCommand
        receipts[frozen.operationId]?.let { (old, receipt) ->
            return@withLock if (old == frozen) CommitResult.AlreadyApplied(receipt) else CommitResult.InvalidCommand
        }
        val before = state.value
        if (before.epoch != frozen.expectedEpoch || before.learning.revision != frozen.expectedRevision ||
            before.learning.session?.id != frozen.expectedSessionId) return@withLock CommitResult.Conflict
        val fail = fault.also { fault = CommitFault.NONE }
        if (fail == CommitFault.BEFORE_WRITE) return@withLock CommitResult.Failed(StorageError.UNAVAILABLE)
        val receipt = CommitReceipt(frozen.operationId, frozen.updated.epoch, frozen.updated.learning.revision)
        receipts[frozen.operationId] = frozen to receipt
        state.value = frozen.updated.detached()
        if (fail == CommitFault.AFTER_COMMIT) CommitResult.Failed(StorageError.UNAVAILABLE) else CommitResult.Applied(receipt)
    }
}
