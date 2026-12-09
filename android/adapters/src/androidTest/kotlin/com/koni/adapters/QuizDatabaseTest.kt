package com.koni.adapters

import androidx.test.platform.app.InstrumentationRegistry
import com.koni.core.*
import com.koni.testkit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class QuizDatabaseTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun durableContractAndReopenKeepAnswerAndOrder() = runBlocking {
        val name = "quiz-contract-test.db"; context.deleteDatabase(name)
        var learning = RoomLearningStore.open(context, Dispatchers.IO, name)
        try {
            learning.snapshot()
            var quiz = learning.quizStore()
            QuizStoreContract(quiz, learning) { quiz.fault = when(it) {
                CommitFault.NONE -> StoreFault.NONE; CommitFault.BEFORE_WRITE -> StoreFault.BEFORE_WRITE; CommitFault.AFTER_COMMIT -> StoreFault.AFTER_COMMIT
            } }.verify()
            val before = quiz.snapshot()
            val session = QuizSession("reopen", listOf(QuizQuestion("a", listOf("b", "a"))), answers = listOf(QuizAnswer("a", "b")))
            val command = PrepareQuizCommit(SequenceIdSource()).change(before, session)
            quiz.fault = StoreFault.AFTER_PROGRESS
            assertTrue(quiz.commit(command) is CommitResult.Failed)
            assertEquals(before, quiz.snapshot())
            assertTrue(quiz.commit(command) is CommitResult.Applied)
            learning.close(); learning = RoomLearningStore.open(context, Dispatchers.IO, name); quiz = learning.quizStore()
            assertEquals(session, quiz.snapshot().session)
        } finally { learning.close(); context.deleteDatabase(name) }
    }
    @Test fun malformedQuizIsClearedWithoutChangingLearning() = runBlocking {
        val name = "quiz-corrupt-test.db"; context.deleteDatabase(name)
        val learning = RoomLearningStore.open(context, Dispatchers.IO, name)
        try {
            val before = learning.snapshot(); val quiz = learning.quizStore()
            quiz.snapshot()
            android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, 0).use {
                it.execSQL("UPDATE quiz_state SET payload=? WHERE id=1", arrayOf("{\"version\":99}"))
            }
            assertTrue(quiz.snapshot().recovered)
            assertNull(quiz.snapshot().session)
            assertEquals(before, learning.snapshot())
        } finally { learning.close(); context.deleteDatabase(name) }
    }
    @Test fun versionOneMigrationPreservesLearningAndAddsEmptyQuiz() = runBlocking {
        val name = "quiz-v1-migration.db"; context.deleteDatabase(name)
        var learning = RoomLearningStore.open(context, Dispatchers.IO, name)
        val ids = SequenceIdSource("migration")
        val before = learning.snapshot()
        val session = LearningSession("v1-session", SignScope.ALL, listOf("a", "b"), LearningMode.LEARN, 1,
            listOf(LearningAnswer("a", Rating.KNOWN)), undo = UndoSnapshot("a", null, 0))
        val updated = before.copy(onboarded = true, learning = before.learning.copy(
            progress = mapOf("a" to ReviewProgress(1, java.time.Instant.parse("2026-10-22T00:00:00.123456789Z"), Rating.KNOWN, 1)), session = session))
        assertTrue(learning.commit(PrepareLearningCommit(ids).change(before, updated)) is CommitResult.Applied)
        val saved = learning.snapshot(); learning.close()
        android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, 0).use {
            it.execSQL("DROP TABLE IF EXISTS quiz_state"); it.execSQL("DROP TABLE IF EXISTS quiz_receipts"); it.version = 1
        }
        learning = RoomLearningStore.open(context, Dispatchers.IO, name)
        try { assertEquals(saved, learning.snapshot()); assertNull(learning.quizStore().snapshot().session) }
        finally { learning.close(); context.deleteDatabase(name) }
    }
}
