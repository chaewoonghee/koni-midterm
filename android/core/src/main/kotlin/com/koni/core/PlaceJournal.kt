package com.koni.core

data class PlaceReview(val placeId: String, val rating: Int, val text: String, val updatedAt: Long)
data class PlaceNote(val placeId: String, val text: String, val updatedAt: Long)

interface PlaceJournalPort {
    suspend fun review(placeId: String): PlaceReview?
    suspend fun saveReview(review: PlaceReview)
    suspend fun removeReview(placeId: String)
    suspend fun note(placeId: String): PlaceNote?
    suspend fun saveNote(note: PlaceNote)
    suspend fun removeNote(placeId: String)
}

class SavePlaceReview(private val journal: PlaceJournalPort) {
    suspend operator fun invoke(placeId: String, rating: Int, text: String, updatedAt: Long) {
        require(placeId.isNotBlank() && rating in 1..5)
        val clean = text.trim()
        require(clean.length in 5..500)
        journal.saveReview(PlaceReview(placeId, rating, clean, updatedAt))
    }
}

class SavePlaceNote(private val journal: PlaceJournalPort) {
    suspend operator fun invoke(placeId: String, text: String, updatedAt: Long) {
        require(placeId.isNotBlank())
        val clean = text.trim()
        require(clean.length <= 2000)
        if (clean.isEmpty()) journal.removeNote(placeId)
        else journal.saveNote(PlaceNote(placeId, clean, updatedAt))
    }
}
