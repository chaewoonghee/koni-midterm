package com.koni.app.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koni.core.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CommunityUiState(val subject: ReviewSubject? = null, val configured: Boolean = false,
    val reviews: List<SharedReview> = emptyList(), val mine: SharedReview? = null, val cursor: String? = null,
    val draft: String = "", val rating: Int = 5, val dirty: Boolean = false,
    val loading: Boolean = false, val saving: Boolean = false, val error: String? = null, val notice: String? = null)

class CommunityReviewsViewModel(private val port: CommunityReviewsPort, private val saved: SavedStateHandle) : ViewModel() {
    private val mutable = MutableStateFlow(CommunityUiState(configured = port.configured))
    val state = mutable.asStateFlow()
    private var generation = 0
    private fun key(subject: ReviewSubject) = "shared:${subject.kind}:${subject.id}"
    fun clear() { generation++; mutable.value = CommunityUiState(configured = port.configured) }
    fun open(subject: ReviewSubject) {
        generation++
        val draft = saved.get<String>(key(subject))
        mutable.value = CommunityUiState(subject = subject, configured = port.configured, draft = draft.orEmpty(), dirty = draft != null)
        if (port.configured) refresh()
    }
    fun draft(value: String) {
        mutable.value = mutable.value.copy(draft = value.take(500), dirty = true, notice = null)
        mutable.value.subject?.let { saved[key(it)] = mutable.value.draft }
    }
    fun rating(value: Int) { mutable.value = mutable.value.copy(rating = value.coerceIn(1, 5)) }
    fun refresh(more: Boolean = false) = viewModelScope.launch {
        val before = mutable.value
        val subject = before.subject ?: return@launch
        if (!port.configured || before.loading || before.saving || (more && before.cursor == null)) return@launch
        val request = generation
        mutable.value = before.copy(loading = true, error = null, notice = null)
        try {
            val page = port.list(subject, if (more) before.cursor else null)
            if (request != generation) return@launch
            val current = mutable.value
            mutable.value = current.copy(reviews = ((if (more) current.reviews else emptyList()) + page.reviews).distinctBy { it.id },
                mine = page.mine, cursor = page.cursor, loading = false,
                draft = if (current.dirty) current.draft else page.mine?.text.orEmpty(),
                rating = if (current.dirty) current.rating else page.mine?.rating ?: 5)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { if (request == generation) mutable.value = mutable.value.copy(loading = false, error = (e as? CommunityFailure)?.code ?: "unavailable") }
    }
    fun publish(language: AppLanguage) = mutate { before ->
        val review = port.publish(requireNotNull(before.subject), before.draft, before.rating, language)
        saved.remove<String>(key(requireNotNull(before.subject)))
        before.copy(mine = review, reviews = listOf(review) + before.reviews.filterNot { it.id == review.id },
            draft = review.text, dirty = false, notice = "published")
    }
    fun remove() = mutate { before ->
        val mine = requireNotNull(before.mine)
        port.remove(mine.id)
        saved.remove<String>(key(requireNotNull(before.subject)))
        before.copy(mine = null, reviews = before.reviews.filterNot { it.id == mine.id }, draft = "", dirty = false, notice = "removed")
    }
    fun report(id: String) = mutate { before -> port.report(id); before.copy(notice = "reported") }
    private fun mutate(action: suspend (CommunityUiState) -> CommunityUiState) = viewModelScope.launch {
        val before = mutable.value
        if (before.subject == null || before.saving || before.loading || !port.configured) return@launch
        val request = generation
        mutable.value = before.copy(saving = true, error = null, notice = null)
        try {
            val result = action(before)
            if (request == generation) mutable.value = result.copy(saving = false, error = null)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { if (request == generation) mutable.value = mutable.value.copy(saving = false, error = (e as? CommunityFailure)?.code ?: "unavailable") }
    }
}
