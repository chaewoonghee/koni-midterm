package com.koni.adapters

import androidx.room.withTransaction
import com.koni.core.NotebookPlace
import com.koni.core.PlaceJournalPort
import com.koni.core.PlaceNote
import com.koni.core.PlaceReview
import com.koni.core.TravelNotebookPort
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class RoomTravelNotebook(private val db: LearningDatabase, private val io: CoroutineDispatcher) : TravelNotebookPort, PlaceJournalPort {
    override suspend fun list(): List<NotebookPlace> = withContext(io) {
        db.notebook().list().map { NotebookPlace(it.placeId, it.signId, it.visited, it.updatedAt) }
    }
    override suspend fun save(placeId: String, signId: String) = withContext(io) {
        require(placeId.isNotBlank() && signId.isNotBlank())
        db.withTransaction {
            val old = db.notebook().byId(placeId)
            db.notebook().put(NotebookRow(placeId, signId, old?.visited ?: false, System.currentTimeMillis()))
        }
    }
    override suspend fun setVisited(placeId: String, visited: Boolean): Unit = withContext(io) {
        db.notebook().visit(placeId, visited, System.currentTimeMillis())
        Unit
    }
    override suspend fun remove(placeId: String): Unit = withContext(io) { db.notebook().delete(placeId); Unit }
    override suspend fun review(placeId: String): PlaceReview? = withContext(io) {
        db.journal().review(placeId)?.let { PlaceReview(it.placeId, it.rating, it.text, it.updatedAt) }
    }
    override suspend fun saveReview(review: PlaceReview): Unit = withContext(io) {
        require(review.placeId.isNotBlank() && review.rating in 1..5 && review.text.trim().length in 5..500)
        db.journal().putReview(PlaceReviewRow(review.placeId, review.rating, review.text.trim(), review.updatedAt))
    }
    override suspend fun removeReview(placeId: String): Unit = withContext(io) { db.journal().deleteReview(placeId); Unit }
    override suspend fun note(placeId: String): PlaceNote? = withContext(io) {
        db.journal().note(placeId)?.let { PlaceNote(it.placeId, it.text, it.updatedAt) }
    }
    override suspend fun saveNote(note: PlaceNote): Unit = withContext(io) {
        require(note.placeId.isNotBlank() && note.text.trim().length in 1..2000)
        db.journal().putNote(PlaceNoteRow(note.placeId, note.text.trim(), note.updatedAt))
    }
    override suspend fun removeNote(placeId: String): Unit = withContext(io) { db.journal().deleteNote(placeId); Unit }
}
