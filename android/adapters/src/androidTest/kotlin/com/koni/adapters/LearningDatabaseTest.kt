package com.koni.adapters

import androidx.test.platform.app.InstrumentationRegistry
import com.koni.core.*
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class LearningDatabaseTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun everyExportedDatabaseSchemaUpgradesToCurrentWithoutLosingLearningRows() = runBlocking {
        val hashes = mapOf(
            1 to "906c0b43bc93108b0b2f04bfe1397dda",
            2 to "029554dceadb7a09b5f4e8a926e053cd",
            3 to "4737111a43d51c1b963dc6794043e9bf",
            4 to "90c36fbed8a9f5f40a9a2d8b9de5f9bd",
        )
        val laterTables = mapOf(
            1 to listOf("quiz_state", "quiz_receipts", "saved_photos", "travel_notebook", "place_reviews", "place_notes"),
            2 to listOf("saved_photos", "travel_notebook", "place_reviews", "place_notes"),
            3 to listOf("travel_notebook", "place_reviews", "place_notes"),
            4 to listOf("place_reviews", "place_notes"),
        )
        hashes.forEach { (version, hash) ->
            val name = "phase21-schema-$version-${System.nanoTime()}.db"
            context.deleteDatabase(name)
            var store = RoomLearningStore.open(context, Dispatchers.IO, name)
            val before = store.snapshot()
            val command = PrepareLearningCommit(SystemIdSource()).change(before, before.copy(onboarded = true,
                learning = before.learning.copy(progress = mapOf("persisted" to ReviewProgress(2,
                    java.time.Instant.parse("2026-10-24T00:00:00Z"), Rating.KNOWN, 4)))))
            assertTrue(store.commit(command) is CommitResult.Applied)
            val expected = store.snapshot()
            store.close()
            android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, 0).use { db ->
                laterTables.getValue(version).forEach { db.execSQL("DROP TABLE IF EXISTS $it") }
                db.execSQL("UPDATE room_master_table SET identity_hash=? WHERE id=42", arrayOf(hash))
                db.version = version
            }
            store = RoomLearningStore.open(context, Dispatchers.IO, name)
            try {
                assertEquals("schema $version", expected, store.snapshot())
                assertTrue(store.photoDatabaseForTesting().photos().all().isEmpty())
                assertTrue(store.travelNotebook().list().isEmpty())
            } finally { store.close(); context.deleteDatabase(name) }
        }
    }
    @Test fun corruptLearningCanBeResetWithoutDeletingPersonalRecordsOrPhotos() = runBlocking {
        val name = "phase21-corrupt-learning-${System.nanoTime()}.db"
        context.deleteDatabase(name)
        val store = RoomLearningStore.open(context, Dispatchers.IO, name)
        var photo: java.io.File? = null
        try {
            val notebook = store.travelNotebook()
            notebook.save("assets/signs/pharmacy.jpg", "pharmacy")
            notebook.saveReview(PlaceReview("assets/signs/pharmacy.jpg", 5, "helpful", 123L))
            notebook.saveNote(PlaceNote("assets/signs/pharmacy.jpg", "open late", 456L))
            val savedPhoto = context.filesDir.resolve("phase21-photo-${System.nanoTime()}.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            photo = savedPhoto
            val photoId = savedPhoto.nameWithoutExtension
            store.photoDatabaseForTesting().photos().insert(SavedPhotoRow(photoId, savedPhoto.absolutePath, "image/jpeg", 3, 2, 2, "saved", 789L, "READY"))
            val learning = store.snapshot()
            val session = LearningSession("corrupt", SignScope.ALL, listOf("a", "b"), LearningMode.LEARN)
            assertTrue(store.commit(PrepareLearningCommit(SystemIdSource()).change(learning,
                learning.copy(onboarded = true, learning = learning.learning.copy(progress = mapOf("a" to ReviewProgress(1,
                    java.time.Instant.parse("2026-10-23T00:00:00Z"), Rating.KNOWN, 1)), session = session)))) is CommitResult.Applied)
            val quiz = store.quizStore()
            val quizBefore = quiz.snapshot()
            assertTrue(quiz.commit(PrepareQuizCommit(SystemIdSource()).change(quizBefore,
                QuizSession("before-corruption", listOf(QuizQuestion("a", listOf("a", "b")))))) is CommitResult.Applied)
            android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, 0).use {
                it.execSQL("UPDATE learning_session SET undoJson=? WHERE id=1", arrayOf("{broken"))
            }
            try { store.snapshot(); fail("The corrupted learning snapshot must be reported before explicit recovery") }
            catch (expected: LearningReadFailed) { assertEquals(StorageError.CORRUPT, expected.error) }

            val recovered = store.recoverReset()
            assertFalse(recovered.onboarded)
            assertTrue(recovered.learning.progress.isEmpty())
            assertNull(recovered.learning.session)
            assertNull(quiz.snapshot().session)
            assertEquals("pharmacy", notebook.list().single().signId)
            assertEquals("helpful", notebook.review("assets/signs/pharmacy.jpg")?.text)
            assertEquals("open late", notebook.note("assets/signs/pharmacy.jpg")?.text)
            assertEquals(photoId, store.photoDatabaseForTesting().photos().byId(photoId)?.id)
            assertTrue(savedPhoto.isFile)
        } finally { store.close(); context.deleteDatabase(name); photo?.delete() }
    }
    @Test fun corruptUndoIsReportedWithoutWritingOrDeletingTheOriginal() = runBlocking {
        val name = "corrupt-codec-test.db"
        context.deleteDatabase(name)
        val store = RoomLearningStore.open(context, Dispatchers.IO, name)
        try {
            val initial = store.snapshot()
            val session = LearningSession("corrupt-session", SignScope.ALL, listOf("a", "b"), LearningMode.LEARN, 1,
                listOf(LearningAnswer("a", Rating.KNOWN)), undo = UndoSnapshot("a", null, 0))
            val next = initial.copy(learning = LearningSnapshot(session = session, revision = initial.learning.revision + 1))
            assertTrue(store.commit(LearningCommit("seed-corrupt-test", initial.epoch, initial.learning.revision, null, next)) is CommitResult.Applied)
            android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, 0).use {
                it.execSQL("UPDATE learning_session SET undoJson=? WHERE id=1", arrayOf("{\"version\":99}"))
            }
            val command = LearningCommit("after-corruption", next.epoch, next.learning.revision, session.id,
                next.copy(learning = next.learning.copy(revision = next.learning.revision + 1)))
            assertEquals(CommitResult.Failed(StorageError.CORRUPT), store.commit(command))
            try { store.snapshot(); fail("Corrupt snapshots must use a typed error") }
            catch (expected: LearningReadFailed) { assertEquals(StorageError.CORRUPT, expected.error) }
            android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, 1).use { db ->
                db.rawQuery("SELECT undoJson FROM learning_session WHERE id=1", null).use {
                    assertTrue(it.moveToFirst()); assertEquals("{\"version\":99}", it.getString(0))
                }
                db.rawQuery("SELECT COUNT(*) FROM command_receipts WHERE operationId='after-corruption'", null).use {
                    assertTrue(it.moveToFirst()); assertEquals(0, it.getInt(0))
                }
            }
        } finally { store.close(); context.deleteDatabase(name) }
    }
    @Test fun unsupportedSchemaIsRejectedWithoutDeletingUserRows() = runBlocking {
        val name = "future-schema-test.db"
        context.deleteDatabase(name)
        var store = RoomLearningStore.open(context, Dispatchers.IO, name)
        val before = store.snapshot()
        val command = LearningCommit("schema-preserve", before.epoch, before.learning.revision, null,
            before.copy(onboarded = true, learning = before.learning.copy(revision = before.learning.revision + 1)))
        assertTrue(store.commit(command) is CommitResult.Applied)
        store.close()
        android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, 0).use { it.version = 6 }
        store = RoomLearningStore.open(context, Dispatchers.IO, name)
        try {
            try { store.snapshot(); fail("Unsupported downgrade must fail") }
            catch (expected: IllegalStateException) { assertTrue(expected.message.orEmpty().contains("migration", ignoreCase = true)) }
            android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, 1).use { db ->
                db.rawQuery("SELECT onboarded FROM learning_state WHERE id=1", null).use { assertTrue(it.moveToFirst()); assertEquals(1, it.getInt(0)) }
            }
        } finally { store.close(); context.deleteDatabase(name) }
    }

    @Test fun versionTwoLearningRowsSurvivePhotoLibraryMigration() = runBlocking {
        val name = "phase13-v2-migration-${System.nanoTime()}.db"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE learning_state (id INTEGER NOT NULL, epoch INTEGER NOT NULL, revision INTEGER NOT NULL, onboarded INTEGER NOT NULL, scope TEXT NOT NULL, layout TEXT NOT NULL, PRIMARY KEY(id))")
            db.execSQL("CREATE TABLE review_progress (signId TEXT NOT NULL, streak INTEGER NOT NULL, next TEXT NOT NULL, rating TEXT NOT NULL, count INTEGER NOT NULL, PRIMARY KEY(signId))")
            db.execSQL("CREATE TABLE learning_session (id INTEGER NOT NULL, sessionId TEXT NOT NULL, scope TEXT NOT NULL, mode TEXT NOT NULL, cursor INTEGER NOT NULL, status TEXT NOT NULL, undoJson TEXT, PRIMARY KEY(id))")
            db.execSQL("CREATE TABLE session_items (ordinal INTEGER NOT NULL, signId TEXT NOT NULL, PRIMARY KEY(ordinal))")
            db.execSQL("CREATE TABLE session_answers (ordinal INTEGER NOT NULL, signId TEXT NOT NULL, rating TEXT NOT NULL, PRIMARY KEY(ordinal))")
            db.execSQL("CREATE TABLE session_excluded (signId TEXT NOT NULL, PRIMARY KEY(signId))")
            db.execSQL("CREATE TABLE command_receipts (operationId TEXT NOT NULL, payloadHash TEXT NOT NULL, epoch INTEGER NOT NULL, revision INTEGER NOT NULL, PRIMARY KEY(operationId))")
            db.execSQL("CREATE TABLE quiz_state (id INTEGER NOT NULL, revision INTEGER NOT NULL, payload TEXT, PRIMARY KEY(id))")
            db.execSQL("CREATE TABLE quiz_receipts (operationId TEXT NOT NULL, payloadHash TEXT NOT NULL, epoch INTEGER NOT NULL, revision INTEGER NOT NULL, PRIMARY KEY(operationId))")
            db.execSQL("INSERT INTO learning_state VALUES (1,7,12,1,'ALL','REVIEW_LEFT')")
            db.execSQL("INSERT INTO review_progress VALUES ('pharmacy',2,'2026-10-23T00:00:00Z','KNOWN',4)")
            db.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
            db.execSQL("INSERT INTO room_master_table (id,identity_hash) VALUES (42,'029554dceadb7a09b5f4e8a926e053cd')")
            db.version = 2
        }
        val store = RoomLearningStore.open(context, Dispatchers.IO, name)
        try {
            val snapshot = store.snapshot()
            assertEquals(7L, snapshot.epoch)
            assertEquals(12L, snapshot.learning.revision)
            assertTrue(snapshot.onboarded)
            assertEquals(4L, snapshot.learning.progress.getValue("pharmacy").count)
            assertTrue(store.photoDatabaseForTesting().photos().all().isEmpty())
        } finally { store.close(); context.deleteDatabase(name) }
    }
    @Test fun legacyOnboardingIsCopiedOnceAndResetDoesNotReimportIt() = runBlocking {
        val name = "migration-target-test.db"
        val legacy = "migration-source-test.db"
        context.deleteDatabase(name); context.deleteDatabase(legacy)
        context.openOrCreateDatabase(legacy, 0, null).use {
            it.execSQL("CREATE TABLE onboarding (id INTEGER PRIMARY KEY, completed INTEGER NOT NULL)")
            it.execSQL("INSERT INTO onboarding VALUES (1,1)")
        }
        var store = RoomLearningStore.open(context, Dispatchers.IO, name, legacy)
        try {
            assertTrue(store.snapshot().onboarded)
            val reset = PrepareLearningCommit(object : IdSource { override fun nextId() = "reset-migrated" }).reset(store.snapshot())
            assertTrue(store.commit(reset) is CommitResult.Applied)
            store.close()
            store = RoomLearningStore.open(context, Dispatchers.IO, name, legacy)
            assertFalse(store.snapshot().onboarded)
            assertTrue(context.getDatabasePath(legacy).isFile)
        } finally { store.close(); context.deleteDatabase(name); context.deleteDatabase(legacy) }
    }
    @Test fun resetKeepsNotebookReviewAndPersonalNoteRows() = runBlocking {
        val name = "reset-preserves-personal-records-${System.nanoTime()}.db"
        context.deleteDatabase(name)
        val store = RoomLearningStore.open(context, Dispatchers.IO, name)
        var photoFile: java.io.File? = null
        try {
            val notebook = store.travelNotebook()
            notebook.save("assets/signs/pharmacy.jpg", "pharmacy")
            notebook.setVisited("assets/signs/pharmacy.jpg", true)
            notebook.saveReview(PlaceReview("assets/signs/pharmacy.jpg", 5, "Helpful pharmacy", 123L))
            notebook.saveNote(PlaceNote("assets/signs/pharmacy.jpg", "Open late", 456L))
            val photo = context.filesDir.resolve("reset-preserved-${System.nanoTime()}.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
            photoFile = photo
            val photoId = photo.nameWithoutExtension
            store.photoDatabaseForTesting().photos().insert(SavedPhotoRow(photoId, photo.absolutePath, "image/jpeg", 3, 2, 2, "saved", 789L, "READY"))
            val quiz = store.quizStore()
            val quizBefore = quiz.snapshot()
            assertTrue(quiz.commit(PrepareQuizCommit(SystemIdSource()).change(quizBefore,
                QuizSession("active-before-reset", listOf(QuizQuestion("a", listOf("a", "b")))))) is CommitResult.Applied)

            val command = PrepareLearningCommit(SystemIdSource()).reset(store.snapshot())
            assertTrue(store.commit(command) is CommitResult.Applied)
            assertEquals(listOf(NotebookPlace("assets/signs/pharmacy.jpg", "pharmacy", true,
                notebook.list().single().updatedAt)), notebook.list())
            assertEquals(PlaceReview("assets/signs/pharmacy.jpg", 5, "Helpful pharmacy", 123L), notebook.review("assets/signs/pharmacy.jpg"))
            assertEquals(PlaceNote("assets/signs/pharmacy.jpg", "Open late", 456L), notebook.note("assets/signs/pharmacy.jpg"))
            assertEquals(photoId, store.photoDatabaseForTesting().photos().byId(photoId)?.id)
            assertTrue(photo.isFile)
            assertNull(quiz.snapshot().session)
        } finally { store.close(); context.deleteDatabase(name); photoFile?.delete() }
    }
    @Test fun sharedContractWithRealRollbackAndObservation() = runBlocking {
        val name = "common-store-contract.db"
        context.deleteDatabase(name)
        val store = RoomLearningStore.open(context, Dispatchers.IO, name)
        try {
            com.koni.testkit.LearningStoreContract.verify(store,
                { store.fault = StoreFault.AFTER_PROGRESS }, { store.fault = StoreFault.AFTER_COMMIT })
        } finally { store.close(); context.deleteDatabase(name) }
    }
    @Test fun lostResponseReopenAndUndoPreservePreciseSnapshot() = runBlocking {
        val name = "store-contract-test.db"
        context.deleteDatabase(name)
        val store = RoomLearningStore.open(context, Dispatchers.IO, name)
        val progress = ReviewProgress(1, Instant.parse("2026-10-21T01:02:03.123456789Z"), Rating.KNOWN, 1)
        val session = LearningSession("session", SignScope.ALL, listOf("a", "b"), LearningMode.LEARN, 1,
            listOf(LearningAnswer("a", Rating.KNOWN)), undo = UndoSnapshot("a", null, 0))
        val next = StoredLearning(learning = LearningSnapshot(mapOf("a" to progress), session, 1), onboarded = true)
        val command = LearningCommit("rate", 0, 0, null, next)
        store.fault = StoreFault.AFTER_COMMIT
        assertTrue(store.commit(command) is CommitResult.Failed)
        store.close()
        val reopened = RoomLearningStore.open(context, Dispatchers.IO, name)
        try {
            assertEquals(next, reopened.snapshot())
            assertTrue(reopened.commit(command) is CommitResult.AlreadyApplied)
            assertEquals(CommitResult.InvalidCommand, reopened.commit(command.copy(updated = next.copy(onboarded = false))))
            val undone = LearningRules(java.time.Clock.systemUTC(), object : IdSource { override fun nextId() = "unused" }).undo(next.learning)
            val undo = LearningCommit("undo", 0, 1, "session", next.copy(learning = undone))
            assertTrue(reopened.commit(undo) is CommitResult.Applied)
            assertEquals(emptyMap<String, ReviewProgress>(), reopened.snapshot().learning.progress)
            assertEquals(0, reopened.snapshot().learning.session!!.cursor)
        } finally { reopened.close(); context.deleteDatabase(name) }
    }
}
