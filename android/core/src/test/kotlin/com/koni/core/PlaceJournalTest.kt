package com.koni.core

import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class PlaceJournalTest {
    @Test fun reviewEnforcesLengthAndRatingAndPersistsPrivateRecord() = runTest {
        val fake = FakeJournal(); val save = SavePlaceReview(fake)
        save("scene", 5, "  정말 좋아요!  ", 1)
        assertEquals(PlaceReview("scene", 5, "정말 좋아요!", 1), fake.review("scene"))
        assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { save("scene", 6, "좋아요!", 2) } }
        assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { save("scene", 3, "짧아", 2) } }
        assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { save("scene", 3, "x".repeat(501), 2) } }
    }

    @Test fun noteAllowsTwoThousandCharactersAndBlankDeletes() = runTest {
        val fake = FakeJournal(); val save = SavePlaceNote(fake)
        save("scene", "x".repeat(2000), 1)
        assertEquals(2000, fake.note("scene")!!.text.length)
        assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { save("scene", "x".repeat(2001), 2) } }
        save("scene", "  ", 3)
        assertNull(fake.note("scene"))
    }

    private class FakeJournal : PlaceJournalPort {
        private val reviews = mutableMapOf<String, PlaceReview>(); private val notes = mutableMapOf<String, PlaceNote>()
        override suspend fun review(placeId: String) = reviews[placeId]
        override suspend fun saveReview(review: PlaceReview) { reviews[review.placeId] = review }
        override suspend fun removeReview(placeId: String) { reviews.remove(placeId) }
        override suspend fun note(placeId: String) = notes[placeId]
        override suspend fun saveNote(note: PlaceNote) { notes[note.placeId] = note }
        override suspend fun removeNote(placeId: String) { notes.remove(placeId) }
    }
}
