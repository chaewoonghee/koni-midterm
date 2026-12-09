package com.koni.adapters

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.koni.core.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Shares the learning database so reset/epoch checks and quiz writes are one transaction. */
class RoomQuizStore internal constructor(private val database: LearningDatabase, private val io: CoroutineDispatcher,
    private val initializeLearning: suspend () -> StoredLearning) : QuizStore {
    internal var fault = StoreFault.NONE
    private val dao get() = database.quiz()
    private fun read(): StoredQuiz {
        val epoch = requireNotNull(database.learning().state()).epoch
        val row = dao.state() ?: QuizStateRow(revision = 0, payload = null).also(dao::state)
        var recovered = false
        val session = row.payload?.let { payload ->
            try { require(payload.length <= 100_000); QuizCodec.decode(payload) }
            catch (_: IllegalArgumentException) { recovered = true; null }
            catch (_: org.json.JSONException) { recovered = true; null }
        }
        if (recovered) {
            val revision = Math.addExact(row.revision, 1)
            dao.state(QuizStateRow(revision = revision, payload = null))
            return StoredQuiz(epoch, revision, recovered = true)
        }
        return StoredQuiz(epoch, row.revision, session)
    }
    override suspend fun snapshot(): StoredQuiz = withContext(io) {
        initializeLearning()
        database.withTransaction { read() }
    }
    override suspend fun commit(command: QuizCommit): CommitResult = withContext(io) {
        val frozen = command.detached()
        if (!frozen.valid()) return@withContext CommitResult.InvalidCommand
        val payloadHash = QuizCodec.hash(frozen)
        val failure = fault.also { fault = StoreFault.NONE }
        try {
            initializeLearning()
            val result = database.withTransaction<CommitResult> {
                dao.receipt(frozen.operationId)?.let { receipt ->
                    return@withTransaction if (receipt.payloadHash == payloadHash) CommitResult.AlreadyApplied(CommitReceipt(receipt.operationId, receipt.epoch, receipt.revision)) else CommitResult.InvalidCommand
                }
                val before = read(); val learning = requireNotNull(database.learning().state())
                if (before.epoch != frozen.expectedEpoch || before.revision != frozen.expectedRevision ||
                    (frozen.expectedLearningRevision != null && learning.revision != frozen.expectedLearningRevision)) return@withTransaction CommitResult.Conflict
                if (failure == StoreFault.BEFORE_WRITE) throw SQLiteException("Injected before quiz write")
                dao.state(QuizStateRow(revision = frozen.updated.revision, payload = frozen.updated.session?.let(QuizCodec::encode)))
                if (failure == StoreFault.AFTER_PROGRESS) throw SQLiteException("Injected inside quiz transaction")
                dao.receipt(QuizReceiptRow(frozen.operationId, payloadHash, before.epoch, frozen.updated.revision))
                CommitResult.Applied(CommitReceipt(frozen.operationId, before.epoch, frozen.updated.revision))
            }
            if (failure == StoreFault.AFTER_COMMIT && result is CommitResult.Applied) CommitResult.Failed(StorageError.UNAVAILABLE) else result
        } catch (e: LearningReadFailed) { CommitResult.Failed(e.error)
        } catch (_: SQLiteException) { CommitResult.Failed(StorageError.UNAVAILABLE) }
    }
}
