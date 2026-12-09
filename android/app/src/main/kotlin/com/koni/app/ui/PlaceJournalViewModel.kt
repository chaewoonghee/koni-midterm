package com.koni.app.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koni.core.PlaceJournalPort
import com.koni.core.PlaceNote
import com.koni.core.PlaceReview
import com.koni.core.SavePlaceNote
import com.koni.core.SavePlaceReview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlaceJournalUiState(
    val placeId: String = "", val review: PlaceReview? = null, val note: PlaceNote? = null,
    val reviewDraft: String = "", val noteDraft: String = "", val rating: Int = 5,
    val loading: Boolean = false, val saving: Boolean = false, val error: String? = null,
)

class PlaceJournalViewModel(private val port: PlaceJournalPort, private val saved: SavedStateHandle) : ViewModel() {
    private val saveReview = SavePlaceReview(port)
    private val saveNote = SavePlaceNote(port)
    private val mutable = MutableStateFlow(PlaceJournalUiState())
    val state = mutable.asStateFlow()
    private var loadGeneration = 0

    fun open(placeId: String) {
        if (placeId.isBlank()) return
        val generation = ++loadGeneration
        mutable.value = PlaceJournalUiState(
            placeId = placeId,
            reviewDraft = saved["review:$placeId"] ?: "",
            noteDraft = saved["note:$placeId"] ?: "",
            loading = true,
        )
        viewModelScope.launch {
            try {
                val review = port.review(placeId)
                val note = port.note(placeId)
                if (generation != loadGeneration) return@launch
                val current = mutable.value
                mutable.value = current.copy(review = review, note = note,
                    reviewDraft = saved["review:$placeId"] ?: review?.text.orEmpty(),
                    noteDraft = saved["note:$placeId"] ?: note?.text.orEmpty(),
                    rating = review?.rating ?: 5, loading = false)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                if (generation == loadGeneration) mutable.value = mutable.value.copy(loading = false, error = "load")
            }
        }
    }

    fun reviewDraft(value: String) {
        val id = mutable.value.placeId
        mutable.value = mutable.value.copy(reviewDraft = value, error = null)
        if (id.isNotBlank()) saved["review:$id"] = value
    }
    fun noteDraft(value: String) {
        val id = mutable.value.placeId
        mutable.value = mutable.value.copy(noteDraft = value, error = null)
        if (id.isNotBlank()) saved["note:$id"] = value
    }
    fun rating(value: Int) { mutable.value = mutable.value.copy(rating = value.coerceIn(1, 5)) }

    fun saveReview() = viewModelScope.launch {
        val state = mutable.value
        if (state.saving) return@launch
        mutable.value = state.copy(saving = true, error = null)
        try {
            val updatedAt = System.currentTimeMillis()
            saveReview(state.placeId, state.rating, state.reviewDraft, updatedAt)
            if (mutable.value.placeId == state.placeId) mutable.value = mutable.value.copy(review = PlaceReview(state.placeId, state.rating, state.reviewDraft.trim(), updatedAt), saving = false)
            saved.remove<String>("review:${state.placeId}")
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { if (mutable.value.placeId == state.placeId) mutable.value = mutable.value.copy(saving = false, error = "review") }
    }

    fun removeReview() = viewModelScope.launch {
        val state = mutable.value
        if (state.saving || state.placeId.isBlank()) return@launch
        val id = state.placeId
        mutable.value = state.copy(saving = true, error = null)
        try {
            port.removeReview(id)
            if (mutable.value.placeId == id) mutable.value = mutable.value.copy(review = null, reviewDraft = "", rating = 5, saving = false, error = null)
            saved.remove<String>("review:$id")
        }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { if (mutable.value.placeId == id) mutable.value = mutable.value.copy(saving = false, error = "review") }
    }

    fun saveNote() = viewModelScope.launch {
        val state = mutable.value
        if (state.saving) return@launch
        mutable.value = state.copy(saving = true, error = null)
        try {
            val updatedAt = System.currentTimeMillis()
            saveNote(state.placeId, state.noteDraft, updatedAt)
            val clean = state.noteDraft.trim()
            if (mutable.value.placeId == state.placeId) mutable.value = mutable.value.copy(note = clean.takeIf(String::isNotEmpty)?.let { PlaceNote(state.placeId, it, updatedAt) }, noteDraft = clean, saving = false)
            saved.remove<String>("note:${state.placeId}")
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { if (mutable.value.placeId == state.placeId) mutable.value = mutable.value.copy(saving = false, error = "note") }
    }
}
