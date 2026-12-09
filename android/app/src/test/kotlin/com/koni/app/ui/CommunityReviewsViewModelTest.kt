package com.koni.app.ui

import androidx.lifecycle.SavedStateHandle
import com.koni.core.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CommunityReviewsViewModelTest {
    private val subject = ReviewSubject("expression", "pull-door", "당기세요")
    private val review = SharedReview("review-id", "Traveler abc", "이 표현을 자주 봤어요.", 4, "ko", 1, true)
    private fun checkModel(block: suspend TestScope.() -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try { block() } finally { Dispatchers.resetMain() }
    }
    @Test fun missingServerNeverInventsReviewsOrSendsAPublication() = checkModel {
        val port = FakePort(false)
        val vm = CommunityReviewsViewModel(port, SavedStateHandle())
        vm.open(subject); vm.draft("자주 보이는 표현이에요."); vm.publish(AppLanguage.KO); advanceUntilIdle()
        assertFalse(vm.state.value.configured)
        assertTrue(vm.state.value.reviews.isEmpty())
        assertEquals(0, port.listCalls); assertNull(port.publishedSubject)
        assertNull(vm.state.value.notice)
    }
    @Test fun failedPublicationKeepsDraftAndSuccessfulPublicationCanBeEditedAndDeleted() = checkModel {
        val port = FakePort(true)
        val saved = SavedStateHandle()
        val vm = CommunityReviewsViewModel(port, saved)
        vm.open(subject); advanceUntilIdle(); vm.draft(review.text); vm.rating(4)
        port.fail = true; vm.publish(AppLanguage.KO); advanceUntilIdle()
        assertEquals(review.text, vm.state.value.draft); assertNotNull(vm.state.value.error)
        assertNull(vm.state.value.mine); assertNull(vm.state.value.notice)
        port.fail = false; vm.publish(AppLanguage.KO); advanceUntilIdle()
        assertEquals(subject, port.publishedSubject)
        assertEquals("published", vm.state.value.notice)
        assertEquals(4, vm.state.value.mine!!.rating)
        vm.remove(); advanceUntilIdle()
        assertEquals(review.id, port.removedId)
        assertNull(vm.state.value.mine); assertTrue(vm.state.value.reviews.isEmpty())
    }
    @Test fun lateResponseCannotMixDifferentExpressionOrBranchReviews() = checkModel {
        val port = FakePort(true)
        port.delayed = CompletableDeferred()
        val vm = CommunityReviewsViewModel(port, SavedStateHandle())
        vm.open(subject); runCurrent()
        val branch = ReviewSubject("place", "kakao:1", "서울 지점", "서울")
        vm.open(branch); runCurrent()
        port.delayed!!.complete(SharedReviewPage(listOf(review), review, null)); advanceUntilIdle()
        assertEquals(branch, vm.state.value.subject)
        assertTrue(vm.state.value.reviews.isEmpty())
    }
    @Test fun typedDraftSurvivesRefreshAndReopening() = checkModel {
        val port = FakePort(true)
        val vm = CommunityReviewsViewModel(port, SavedStateHandle())
        vm.open(subject); advanceUntilIdle(); vm.draft("아직 등록하지 않은 학습 팁이에요.")
        vm.refresh(); advanceUntilIdle(); vm.open(subject); advanceUntilIdle()
        assertEquals("아직 등록하지 않은 학습 팁이에요.", vm.state.value.draft)
    }
    private inner class FakePort(override val configured: Boolean) : CommunityReviewsPort {
        var listCalls = 0
        var fail = false
        var delayed: CompletableDeferred<SharedReviewPage>? = null
        var publishedSubject: ReviewSubject? = null
        var removedId: String? = null
        override suspend fun list(subject: ReviewSubject, cursor: String?): SharedReviewPage {
            listCalls++
            if (subject.kind == "expression") delayed?.let { return it.await() }
            return SharedReviewPage(emptyList(), null, null)
        }
        override suspend fun publish(subject: ReviewSubject, text: String, rating: Int, language: AppLanguage): SharedReview {
            if (fail) throw CommunityFailure("offline")
            publishedSubject = subject
            return review.copy(text = text, rating = rating)
        }
        override suspend fun remove(id: String) { removedId = id }
        override suspend fun report(id: String) {}
    }
}
