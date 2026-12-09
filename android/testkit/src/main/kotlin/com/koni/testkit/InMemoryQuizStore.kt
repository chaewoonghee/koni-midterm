package com.koni.testkit

import com.koni.core.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class InMemoryQuizStore(initial: StoredQuiz = StoredQuiz(), private val learning: LearningStore? = null) : QuizStore {
    private val mutex = Mutex()
    private var state = initial.detached()
    private val receipts = mutableMapOf<String, QuizCommit>()
    var fault = CommitFault.NONE
    private suspend fun read(): StoredQuiz {
        val epoch = learning?.snapshot()?.epoch ?: state.epoch
        if (epoch != state.epoch) state = StoredQuiz(epoch)
        return state.detached()
    }
    override suspend fun snapshot() = mutex.withLock { read() }
    override suspend fun commit(command: QuizCommit): CommitResult = mutex.withLock {
        val frozen = command.detached()
        if (!frozen.valid()) return@withLock CommitResult.InvalidCommand
        receipts[frozen.operationId]?.let { previous -> return@withLock if (previous == frozen)
            CommitResult.AlreadyApplied(CommitReceipt(frozen.operationId, frozen.updated.epoch, frozen.updated.revision)) else CommitResult.InvalidCommand }
        val before = read()
        if (before.epoch != frozen.expectedEpoch || before.revision != frozen.expectedRevision ||
            (frozen.expectedLearningRevision != null && learning?.snapshot()?.learning?.revision != frozen.expectedLearningRevision)) return@withLock CommitResult.Conflict
        val failure = fault.also { fault = CommitFault.NONE }
        if (failure == CommitFault.BEFORE_WRITE) return@withLock CommitResult.Failed(StorageError.UNAVAILABLE)
        receipts[frozen.operationId] = frozen
        state = frozen.updated
        val receipt = CommitReceipt(frozen.operationId, state.epoch, state.revision)
        if (failure == CommitFault.AFTER_COMMIT) CommitResult.Failed(StorageError.UNAVAILABLE) else CommitResult.Applied(receipt)
    }
}
