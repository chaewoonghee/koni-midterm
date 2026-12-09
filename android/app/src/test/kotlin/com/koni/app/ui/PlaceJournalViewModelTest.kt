package com.koni.app.ui

import androidx.lifecycle.SavedStateHandle
import com.koni.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaceJournalViewModelTest {
    @Test fun lateLoadForPreviousPlaceCannotOverwriteCurrentPlace() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val port = FakeJournal(); val vm = PlaceJournalViewModel(port, SavedStateHandle())
            port.reviews["first"] = PlaceReview("first", 5, "Private first-place review", 1)
            vm.open("first"); advanceUntilIdle()
            vm.noteDraft("Private first-place memo")
            port.reviews["old"] = PlaceReview("old", 3, "Old place", 1)
            port.delayPlace = "old"
            vm.open("old"); runCurrent()
            assertNull(vm.state.value.review)
            assertNull(vm.state.value.note)
            assertEquals("", vm.state.value.reviewDraft)
            assertEquals("", vm.state.value.noteDraft)
            vm.open("current"); advanceUntilIdle()
            assertEquals("current", vm.state.value.placeId)
            port.delayedReview.complete(port.reviews["old"])
            advanceUntilIdle()
            assertEquals("current", vm.state.value.placeId)
            assertNull(vm.state.value.review)
        } finally { Dispatchers.resetMain() }
    }

    @Test fun draftSurvivesReopeningAndLanguageIsOutsideStoredUserData() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val port = FakeJournal(); val handle = SavedStateHandle(); val vm = PlaceJournalViewModel(port, handle)
            vm.open("scene"); advanceUntilIdle()
            vm.reviewDraft("  Nice place  "); vm.noteDraft("Bring passport")
            vm.open("scene"); advanceUntilIdle()
            assertEquals("Nice place", vm.state.value.reviewDraft.trim())
            assertEquals("Bring passport", vm.state.value.noteDraft)
            vm.rating(4); vm.saveReview(); vm.saveNote(); advanceUntilIdle()
            assertEquals(PlaceReview("scene", 4, "Nice place", port.review("scene")!!.updatedAt), port.review("scene"))
            assertEquals("Bring passport", port.note("scene")!!.text)
        } finally { Dispatchers.resetMain() }
    }

    @Test fun invalidOrFailedSaveKeepsDraftForRetryAndBlankMemoDeletes() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val port = FakeJournal(); val vm = PlaceJournalViewModel(port, SavedStateHandle())
            vm.open("scene"); advanceUntilIdle()
            vm.reviewDraft("tiny"); vm.saveReview(); advanceUntilIdle()
            assertEquals("review", vm.state.value.error); assertEquals("tiny", vm.state.value.reviewDraft)
            vm.reviewDraft("A longer visit note")
            port.failNext = true; vm.saveReview(); advanceUntilIdle()
            assertEquals("review", vm.state.value.error); assertEquals("A longer visit note", vm.state.value.reviewDraft)
            vm.noteDraft("memo"); vm.saveNote(); advanceUntilIdle(); assertNotNull(port.note("scene"))
            vm.noteDraft("   "); vm.saveNote(); advanceUntilIdle(); assertNull(port.note("scene"))
        } finally { Dispatchers.resetMain() }
    }

    private class FakeJournal : PlaceJournalPort {
        val reviews = mutableMapOf<String, PlaceReview>(); private val notes = mutableMapOf<String, PlaceNote>()
        val delayedReview = CompletableDeferred<PlaceReview?>()
        var delayPlace: String? = null
        var failNext = false
        override suspend fun review(placeId: String) = if (placeId == delayPlace) delayedReview.await() else reviews[placeId]
        override suspend fun saveReview(review: PlaceReview) { if (failNext) { failNext = false; error("disk full") }; reviews[review.placeId] = review }
        override suspend fun removeReview(placeId: String) { reviews.remove(placeId) }
        override suspend fun note(placeId: String) = notes[placeId]
        override suspend fun saveNote(note: PlaceNote) { notes[note.placeId] = note }
        override suspend fun removeNote(placeId: String) { notes.remove(placeId) }
    }
}
