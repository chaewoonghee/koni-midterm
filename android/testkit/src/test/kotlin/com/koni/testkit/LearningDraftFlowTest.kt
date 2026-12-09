package com.koni.testkit

import com.koni.core.*
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class LearningDraftFlowTest {
    private val clock = MutableClock(Instant.parse("2026-10-21T03:00:00Z"))
    private val rules = LearningRules(clock, SequenceIdSource())
    private fun catalog(): SignCatalog {
        val signs = List(100) { Sign("s$it", "표현$it", "food", it < 16, "reading", "photo.jpg", true,
            mapOf(AppLanguage.EN to SignTranslation("Meaning", "Context", "Tip"))) }
        return SignCatalog(signs, signs.take(7).map { it.id }, emptyMap())
    }

    @Test fun `draft flow can start rate pause reopen undo and resume through injected memory port`() = runTest {
        val store = InMemoryLearningDraftStore()
        var flow = LearningDraftService(store, rules)
        val started = flow.start(catalog(), SignScope.ALL)
        val rated = flow.rate(started.target(), Rating.KNOWN)
        assertEquals(1L, rated.progress.getValue("s0").count)
        flow.pause()
        flow = LearningDraftService(store, rules)
        assertEquals(SessionStatus.PAUSED, store.read().session!!.status)
        flow.resume(catalog())
        val undone = flow.undo()
        assertTrue(undone.progress.isEmpty())
        clock.advance(Duration.ofMinutes(5))
        val again = flow.rate(undone.target(), Rating.REVIEW_AGAIN)
        assertEquals(clock.instant().plusSeconds(600), again.progress.getValue("s0").next)
    }

    @Test fun `failed memory write never advances published state and retry does not double count`() = runTest {
        val store = InMemoryLearningDraftStore()
        val flow = LearningDraftService(store, rules)
        val before = flow.start(catalog(), SignScope.ALL)
        store.failNextWrite = true
        assertTrue(runCatching { flow.rate(before.target(), Rating.KNOWN) }.exceptionOrNull() is DraftSaveFailed)
        assertEquals(before, store.read())
        val after = flow.rate(before.target(), Rating.KNOWN)
        assertEquals(1L, after.progress.getValue("s0").count)
        assertTrue(runCatching { flow.rate(before.target(), Rating.KNOWN) }.isFailure)
        assertEquals(after, store.read())
    }

    @Test fun `compare and set rejects two changes derived from the same revision`() = runTest {
        val store = InMemoryLearningDraftStore()
        val before = LearningDraftService(store, rules).start(catalog(), SignScope.ALL)
        val first = rules.rate(before, before.target(), Rating.KNOWN)
        val second = rules.rate(before, before.target(), Rating.REVIEW_AGAIN)
        assertEquals(DraftWrite.APPLIED, store.replace(before.revision, first))
        assertEquals(DraftWrite.CONFLICT, store.replace(before.revision, second))
        assertEquals(first, store.read())
    }

    @Test fun `caller owned collections cannot alter saved state without a commit`() = runTest {
        val history = linkedMapOf("s0" to ReviewProgress(1, clock.instant(), Rating.KNOWN, 1))
        val original = LearningSnapshot(progress = history)
        val frozenHistory = history.toMap()
        val initialStore = InMemoryLearningDraftStore(original)
        history.clear()
        assertEquals(frozenHistory, initialStore.read().progress)

        val store = InMemoryLearningDraftStore()
        val before = LearningDraftService(store, rules).start(catalog(), SignScope.ALL)
        val proposed = rules.rate(before, before.target(), Rating.KNOWN)
        val mutableProgress = proposed.progress.toMutableMap()
        val mutableIds = proposed.session!!.ids.toMutableList()
        val supplied = proposed.copy(progress = mutableProgress, session = proposed.session!!.copy(ids = mutableIds))
        assertEquals(DraftWrite.APPLIED, store.replace(before.revision, supplied))
        mutableProgress.clear()
        mutableIds.clear()
        assertEquals(proposed, store.read())
    }

    @Test fun `a retrieved snapshot cannot be used to mutate memory storage`() = runTest {
        val store = InMemoryLearningDraftStore()
        val initial = LearningDraftService(store, rules).start(catalog(), SignScope.ALL)
        val saved = store.read()
        @Suppress("UNCHECKED_CAST")
        val mutableView = saved.session!!.ids as MutableList<String>
        mutableView.clear()
        assertEquals(100, store.read().session!!.ids.size)
        assertEquals(initial.revision, store.read().revision)
    }
}
