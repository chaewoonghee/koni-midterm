package com.koni.testkit

import com.koni.core.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

/** The same behavioral contract is executed against memory and real Room, without Android in core. */
object LearningStoreContract {
    suspend fun verify(store: LearningStore, failBefore: () -> Unit, loseResponse: () -> Unit) {
        var serial = 0
        val ids = object : IdSource { override fun nextId() = "contract-${serial++}" }
        val prepare = PrepareLearningCommit(ids)
        val rules = LearningRules(Clock.fixed(Instant.parse("2026-10-21T01:02:03.123456789Z"), ZoneOffset.UTC), ids)
        val initial = store.snapshot()
        val session = LearningSession("contract-session", SignScope.ALL, listOf("a", "b"), LearningMode.LEARN)
        val start = prepare.change(initial, initial.copy(learning = LearningSnapshot(session = session, revision = initial.learning.revision + 1)))
        check(store.commit(start) is CommitResult.Applied)
        val started = store.snapshot()
        val rated = rules.rate(started.learning, started.learning.target(), Rating.KNOWN)
        val rate = prepare.change(started, started.copy(learning = rated))
        failBefore()
        check(store.commit(rate) is CommitResult.Failed)
        check(store.snapshot() == started) { "Partial progress/session leaked after rollback" }
        loseResponse()
        check(store.commit(rate) is CommitResult.Failed)
        check(store.snapshot().learning == rated)
        check(store.commit(rate) is CommitResult.AlreadyApplied)
        check(store.commit(rate.copy(updated = rate.updated.copy(onboarded = !rate.updated.onboarded))) == CommitResult.InvalidCommand)
        check(store.commit(rate.copy(operationId = "fast-second")) == CommitResult.Conflict)
        val afterRate = store.snapshot()
        check(afterRate.learning.progress.getValue("a").count == 1L)
        val undo = prepare.change(afterRate, afterRate.copy(learning = rules.undo(afterRate.learning)))
        check(store.commit(undo) is CommitResult.Applied)
        val afterUndo = store.snapshot()
        check(afterUndo.learning.progress.isEmpty() && afterUndo.learning.session!!.cursor == 0)
        val rerate = prepare.change(afterUndo, afterUndo.copy(learning = rules.rate(afterUndo.learning, afterUndo.learning.target(), Rating.REVIEW_AGAIN)))
        check(store.commit(rerate) is CommitResult.Applied)
        check(store.snapshot().learning.progress.getValue("a").count == 1L)
        check(store.commit(rate) is CommitResult.AlreadyApplied) // Old receipt must not replay the old judgment.
        check(store.snapshot().learning.progress.getValue("a").last == Rating.REVIEW_AGAIN)
        val beforeReset = store.snapshot()
        val reset = prepare.reset(beforeReset)
        coroutineScope {
            val observing = async { withTimeout(10_000) { store.observe().first { it.epoch == beforeReset.epoch + 1 } } }
            val winner = async { store.commit(reset) }
            val loser = async { store.commit(reset.copy(operationId = "racing-reset")) }
            val results = listOf(winner.await(), loser.await())
            check(results.count { it is CommitResult.Applied } == 1 && results.count { it == CommitResult.Conflict } == 1)
            val observed = observing.await()
            check(observed == reset.updated) { "Observer saw an incomplete reset" }
        }
        val stale = LearningCommit("stale-epoch", beforeReset.epoch, reset.updated.learning.revision, null,
            beforeReset.copy(learning = beforeReset.learning.copy(revision = reset.updated.learning.revision + 1)))
        check(store.commit(stale) == CommitResult.Conflict)
    }
}
