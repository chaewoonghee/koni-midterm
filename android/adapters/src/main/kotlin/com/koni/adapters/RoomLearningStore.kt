package com.koni.adapters

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteDatabaseCorruptException
import androidx.room.Room
import androidx.room.withTransaction
import com.koni.core.*
import java.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Failure hooks are injected only by integration tests; production always uses NONE. */
enum class StoreFault { NONE, BEFORE_WRITE, AFTER_PROGRESS, AFTER_COMMIT }

class RoomLearningStore private constructor(
    private val context: Context, private val database: LearningDatabase, private val io: CoroutineDispatcher,
    private val legacyName: String,
) : LearningStore, AutoCloseable {
    private val dao get() = database.learning()
    internal var fault = StoreFault.NONE
    private fun initialize() {
        if (dao.state() != null) return
        val legacy = context.getDatabasePath(legacyName)
        val onboarded = if (!legacy.isFile) false else SQLiteDatabase.openDatabase(legacy.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("SELECT completed FROM onboarding WHERE id=1", null).use { it.moveToFirst() && it.getInt(0) == 1 }
        }
        dao.state(LearningStateRow(epoch = 0, revision = 0, onboarded = onboarded, scope = SignScope.ALL.name, layout = RatingLayout.REVIEW_LEFT.name))
    }
    private fun read(): StoredLearning = try {
        val state = requireNotNull(dao.state())
        val progress = dao.progress().associate { it.signId to ReviewProgress(it.streak, Instant.parse(it.next), Rating.valueOf(it.rating), it.count) }
        val session = dao.session()?.let { row -> LearningSession(row.sessionId, SignScope.valueOf(row.scope),
            dao.items().map { it.signId }, LearningMode.valueOf(row.mode), row.cursor,
            dao.answers().map { LearningAnswer(it.signId, Rating.valueOf(it.rating)) }, dao.excluded().map { it.signId }.toSet(),
            row.undoJson?.let(LearningCodec::undo), SessionStatus.valueOf(row.status)) }
        StoredLearning(state.epoch, LearningSnapshot(progress, session, state.revision), state.onboarded,
            SignScope.valueOf(state.scope), RatingLayout.valueOf(state.layout))
    } catch (_: IllegalArgumentException) {
        throw LearningReadFailed(StorageError.CORRUPT)
    } catch (_: java.time.DateTimeException) {
        throw LearningReadFailed(StorageError.CORRUPT)
    } catch (_: org.json.JSONException) {
        throw LearningReadFailed(StorageError.CORRUPT)
    }
    override suspend fun snapshot(): StoredLearning = withContext(io) {
        database.withTransaction { initialize(); read() }
    }
    override suspend fun recoverReset(): StoredLearning = withContext(io) {
        database.withTransaction {
            val old = dao.state()
            val epoch = Math.addExact(old?.epoch ?: 0L, 1L)
            val revision = Math.addExact(old?.revision ?: 0L, 1L)
            dao.clearProgress(); dao.clearSession(); dao.clearItems(); dao.clearAnswers(); dao.clearExcluded()
            database.quiz().clear()
            dao.state(LearningStateRow(epoch = epoch, revision = revision, onboarded = false,
                scope = SignScope.ALL.name, layout = RatingLayout.REVIEW_LEFT.name))
            StoredLearning(epoch = epoch, learning = LearningSnapshot(revision = revision))
        }
    }
    override fun observe(): Flow<StoredLearning> = dao.observeState().map { snapshot() }.distinctUntilChanged()

    override suspend fun commit(command: LearningCommit): CommitResult = withContext(io) {
        val frozen = command.detached()
        if (!frozen.valid()) return@withContext CommitResult.InvalidCommand
        val payload = LearningCodec.payloadHash(frozen)
        val failure = fault.also { fault = StoreFault.NONE }
        try {
            val result = database.withTransaction {
                initialize()
                dao.receipt(frozen.operationId)?.let { receipt ->
                    return@withTransaction if (receipt.payloadHash == payload) CommitResult.AlreadyApplied(
                        CommitReceipt(receipt.operationId, receipt.epoch, receipt.revision)) else CommitResult.InvalidCommand
                }
                val before = read()
                if (before.epoch != frozen.expectedEpoch || before.learning.revision != frozen.expectedRevision ||
                    before.learning.session?.id != frozen.expectedSessionId) return@withTransaction CommitResult.Conflict
                if (failure == StoreFault.BEFORE_WRITE) throw SQLiteException("Injected before write")
                val next = frozen.updated
                if (frozen.reset) database.quiz().clear()
                dao.clearProgress()
                dao.progress(next.learning.progress.map { (id, value) -> ProgressRow(id, value.streak, value.next.toString(), value.last.name, value.count) })
                if (failure == StoreFault.AFTER_PROGRESS) throw SQLiteException("Injected inside transaction")
                dao.clearSession(); dao.clearItems(); dao.clearAnswers(); dao.clearExcluded()
                next.learning.session?.let { session ->
                    dao.session(SessionRow(sessionId = session.id, scope = session.scope.name, mode = session.mode.name,
                        cursor = session.cursor, status = session.status.name, undoJson = session.undo?.let(LearningCodec::undo)))
                    dao.items(session.ids.mapIndexed { index, id -> ItemRow(index, id) })
                    dao.answers(session.answers.mapIndexed { index, answer -> AnswerRow(index, answer.signId, answer.rating.name) })
                    dao.excluded(session.excluded.map(::ExcludedRow))
                }
                dao.state(LearningStateRow(epoch = next.epoch, revision = next.learning.revision, onboarded = next.onboarded,
                    scope = next.selectedScope.name, layout = next.ratingLayout.name))
                dao.receipt(ReceiptRow(frozen.operationId, payload, next.epoch, next.learning.revision))
                CommitResult.Applied(CommitReceipt(frozen.operationId, next.epoch, next.learning.revision))
            }
            if (failure == StoreFault.AFTER_COMMIT && result is CommitResult.Applied) CommitResult.Failed(StorageError.UNAVAILABLE) else result
        } catch (e: LearningReadFailed) {
            CommitResult.Failed(e.error)
        } catch (e: SQLiteDatabaseCorruptException) {
            CommitResult.Failed(StorageError.CORRUPT)
        } catch (e: SQLiteException) {
            CommitResult.Failed(StorageError.UNAVAILABLE)
        }
    }
    override fun close() = database.close()
    fun quizStore(): RoomQuizStore = RoomQuizStore(database, io) { snapshot() }
    fun photoStore(): AndroidPhotoStore = AndroidPhotoStore(context, database, io)
    fun travelNotebook(): RoomTravelNotebook = RoomTravelNotebook(database, io)
    internal fun photoDatabaseForTesting(): LearningDatabase = database
    companion object {
        fun open(context: Context, io: CoroutineDispatcher, name: String = "koni_learning.db",
            legacyName: String = "koni_bootstrap.db"): RoomLearningStore =
            RoomLearningStore(context.applicationContext, Room.databaseBuilder(context.applicationContext, LearningDatabase::class.java, name).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build(), io, legacyName)
    }
}

class StoredOnboarding(private val store: LearningStore, private val ids: IdSource) : OnboardingPort {
    override suspend fun completed(): Boolean = store.snapshot().onboarded
    override suspend fun complete() {
        repeat(8) {
            val before = store.snapshot()
            if (before.onboarded) return
            val command = PrepareLearningCommit(ids).change(before, before.copy(onboarded = true,
                learning = before.learning.copy(revision = Math.addExact(before.learning.revision, 1))))
            when (store.commit(command)) {
                is CommitResult.Applied, is CommitResult.AlreadyApplied -> return
                CommitResult.Conflict -> Unit
                else -> throw java.io.IOException("Onboarding save failed")
            }
        }
        throw java.io.IOException("Onboarding changed concurrently")
    }
}
