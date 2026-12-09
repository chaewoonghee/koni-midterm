package com.koni.adapters

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "learning_state")
data class LearningStateRow(@PrimaryKey val id: Int = 1, val epoch: Long, val revision: Long,
    val onboarded: Boolean, val scope: String, val layout: String)
@Entity(tableName = "review_progress")
data class ProgressRow(@PrimaryKey val signId: String, val streak: Int, val next: String, val rating: String, val count: Long)
@Entity(tableName = "learning_session")
data class SessionRow(@PrimaryKey val id: Int = 1, val sessionId: String, val scope: String, val mode: String,
    val cursor: Int, val status: String, val undoJson: String?)
@Entity(tableName = "session_items")
data class ItemRow(@PrimaryKey val ordinal: Int, val signId: String)
@Entity(tableName = "session_answers")
data class AnswerRow(@PrimaryKey val ordinal: Int, val signId: String, val rating: String)
@Entity(tableName = "session_excluded")
data class ExcludedRow(@PrimaryKey val signId: String)
@Entity(tableName = "command_receipts")
data class ReceiptRow(@PrimaryKey val operationId: String, val payloadHash: String, val epoch: Long, val revision: Long)

@Entity(tableName = "quiz_state")
data class QuizStateRow(@PrimaryKey val id: Int = 1, val revision: Long, val payload: String?)
@Entity(tableName = "quiz_receipts")
data class QuizReceiptRow(@PrimaryKey val operationId: String, val payloadHash: String, val epoch: Long, val revision: Long)

@Entity(tableName = "saved_photos")
data class SavedPhotoRow(
    @PrimaryKey val id: String, val path: String, val mimeType: String, val bytes: Long,
    val width: Int, val height: Int, val name: String, val createdAt: Long, val status: String,
)

@Entity(tableName = "travel_notebook")
data class NotebookRow(@PrimaryKey val placeId: String, val signId: String, val visited: Boolean, val updatedAt: Long)

@Entity(tableName = "place_reviews")
data class PlaceReviewRow(@PrimaryKey val placeId: String, val rating: Int, val text: String, val updatedAt: Long)

@Entity(tableName = "place_notes")
data class PlaceNoteRow(@PrimaryKey val placeId: String, val text: String, val updatedAt: Long)

@Dao
interface NotebookDao {
    @Query("SELECT * FROM travel_notebook ORDER BY visited ASC, updatedAt DESC, placeId ASC") fun list(): List<NotebookRow>
    @Query("SELECT * FROM travel_notebook WHERE placeId=:id") fun byId(id: String): NotebookRow?
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun put(row: NotebookRow)
    @Query("UPDATE travel_notebook SET visited=:visited, updatedAt=:updatedAt WHERE placeId=:id") fun visit(id: String, visited: Boolean, updatedAt: Long): Int
    @Query("DELETE FROM travel_notebook WHERE placeId=:id") fun delete(id: String)
}

@Dao
interface PlaceJournalDao {
    @Query("SELECT * FROM place_reviews WHERE placeId=:id") fun review(id: String): PlaceReviewRow?
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putReview(row: PlaceReviewRow)
    @Query("DELETE FROM place_reviews WHERE placeId=:id") fun deleteReview(id: String)
    @Query("SELECT * FROM place_notes WHERE placeId=:id") fun note(id: String): PlaceNoteRow?
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun putNote(row: PlaceNoteRow)
    @Query("DELETE FROM place_notes WHERE placeId=:id") fun deleteNote(id: String)
}

@Dao
interface PhotoDao {
    @Query("SELECT * FROM saved_photos WHERE status='READY' ORDER BY createdAt DESC") fun ready(): List<SavedPhotoRow>
    @Query("SELECT * FROM saved_photos WHERE id=:id") fun byId(id: String): SavedPhotoRow?
    @Query("SELECT * FROM saved_photos") fun all(): List<SavedPhotoRow>
    @Insert(onConflict = OnConflictStrategy.ABORT) fun insert(row: SavedPhotoRow)
    @Update fun update(row: SavedPhotoRow)
    @Query("DELETE FROM saved_photos WHERE id=:id") fun delete(id: String)
}
@Dao
interface QuizDao {
    @Query("SELECT * FROM quiz_state WHERE id=1") fun state(): QuizStateRow?
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun state(row: QuizStateRow)
    @Query("SELECT * FROM quiz_receipts WHERE operationId=:operationId") fun receipt(operationId: String): QuizReceiptRow?
    @Insert fun receipt(row: QuizReceiptRow)
    @Query("DELETE FROM quiz_state") fun clear()
}

@Dao
interface LearningDao {
    @Query("SELECT * FROM learning_state WHERE id=1") fun state(): LearningStateRow?
    @Query("SELECT * FROM learning_state WHERE id=1") fun observeState(): Flow<LearningStateRow?>
    @Query("SELECT * FROM review_progress ORDER BY signId") fun progress(): List<ProgressRow>
    @Query("SELECT * FROM learning_session WHERE id=1") fun session(): SessionRow?
    @Query("SELECT * FROM session_items ORDER BY ordinal") fun items(): List<ItemRow>
    @Query("SELECT * FROM session_answers ORDER BY ordinal") fun answers(): List<AnswerRow>
    @Query("SELECT * FROM session_excluded ORDER BY signId") fun excluded(): List<ExcludedRow>
    @Query("SELECT * FROM command_receipts WHERE operationId=:operationId") fun receipt(operationId: String): ReceiptRow?
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun state(row: LearningStateRow)
    @Insert fun progress(rows: List<ProgressRow>)
    @Insert fun session(row: SessionRow)
    @Insert fun items(rows: List<ItemRow>)
    @Insert fun answers(rows: List<AnswerRow>)
    @Insert fun excluded(rows: List<ExcludedRow>)
    @Insert fun receipt(row: ReceiptRow)
    @Query("DELETE FROM review_progress") fun clearProgress()
    @Query("DELETE FROM learning_session") fun clearSession()
    @Query("DELETE FROM session_items") fun clearItems()
    @Query("DELETE FROM session_answers") fun clearAnswers()
    @Query("DELETE FROM session_excluded") fun clearExcluded()
}

@Database(entities = [LearningStateRow::class, ProgressRow::class, SessionRow::class, ItemRow::class,
    AnswerRow::class, ExcludedRow::class, ReceiptRow::class, QuizStateRow::class, QuizReceiptRow::class, SavedPhotoRow::class, NotebookRow::class,
    PlaceReviewRow::class, PlaceNoteRow::class], version = 5, exportSchema = true)
abstract class LearningDatabase : RoomDatabase() {
    abstract fun learning(): LearningDao
    abstract fun quiz(): QuizDao
    abstract fun photos(): PhotoDao
    abstract fun notebook(): NotebookDao
    abstract fun journal(): PlaceJournalDao
}

internal val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `quiz_state` (`id` INTEGER NOT NULL, `revision` INTEGER NOT NULL, `payload` TEXT, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `quiz_receipts` (`operationId` TEXT NOT NULL, `payloadHash` TEXT NOT NULL, `epoch` INTEGER NOT NULL, `revision` INTEGER NOT NULL, PRIMARY KEY(`operationId`))")
    }
}

internal val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `saved_photos` (`id` TEXT NOT NULL, `path` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `bytes` INTEGER NOT NULL, `width` INTEGER NOT NULL, `height` INTEGER NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `status` TEXT NOT NULL, PRIMARY KEY(`id`))")
    }
}

internal val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `travel_notebook` (`placeId` TEXT NOT NULL, `signId` TEXT NOT NULL, `visited` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`placeId`))")
    }
}

internal val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `place_reviews` (`placeId` TEXT NOT NULL, `rating` INTEGER NOT NULL, `text` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`placeId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `place_notes` (`placeId` TEXT NOT NULL, `text` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`placeId`))")
    }
}
