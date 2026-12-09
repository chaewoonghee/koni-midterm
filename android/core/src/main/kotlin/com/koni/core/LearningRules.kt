package com.koni.core

import java.time.Clock
import java.time.Duration
import java.time.Instant

enum class Rating { REVIEW_AGAIN, KNOWN }
enum class LearningMode { LEARN, PRACTICE }
enum class SessionStatus { ACTIVE, PAUSED, RESULT, CLOSED }

data class ReviewProgress(val streak: Int, val next: Instant, val last: Rating, val count: Long) {
    init {
        require(streak >= 0 && count > 0)
        require(if (last == Rating.REVIEW_AGAIN) streak == 0 else streak > 0)
    }
}
data class LearningAnswer(val signId: String, val rating: Rating)
data class UndoSnapshot(val signId: String, val previous: ReviewProgress?, val cursor: Int)
data class LearningTarget(val sessionId: String, val signId: String, val revision: Long)
data class LearningQueue(val ids: List<String>, val mode: LearningMode, val newCount: Int)

data class LearningSession(
    val id: String, val scope: SignScope, val ids: List<String>, val mode: LearningMode,
    val cursor: Int = 0, val answers: List<LearningAnswer> = emptyList(),
    val excluded: Set<String> = emptySet(), val undo: UndoSnapshot? = null,
    val status: SessionStatus = SessionStatus.ACTIVE,
) {
    init {
        require(id.isNotBlank() && ids.all { it.isNotBlank() } && excluded.all { it.isNotBlank() })
        require(ids.distinct().size == ids.size && ids.none { it in excluded })
        require(cursor in 0..ids.size && answers.map { it.signId } == ids.take(cursor))
        require(when (status) {
            SessionStatus.ACTIVE, SessionStatus.PAUSED -> cursor < ids.size
            SessionStatus.RESULT -> cursor == ids.size
            SessionStatus.CLOSED -> true
        })
        if (undo != null) {
            require(cursor > 0 && undo.cursor == cursor - 1)
            require(undo.signId == answers.last().signId && ids[undo.cursor] == undo.signId)
        }
    }
}

data class LearningSnapshot(
    val progress: Map<String, ReviewProgress> = emptyMap(),
    val session: LearningSession? = null, val revision: Long = 0,
) {
    init { require(revision >= 0 && progress.keys.all { it.isNotBlank() }) }
    fun target(): LearningTarget {
        val current = requireNotNull(session) { "No session" }
        require(current.status == SessionStatus.ACTIVE || current.status == SessionStatus.PAUSED)
        return LearningTarget(current.id, current.ids[current.cursor], revision)
    }
}

object QueuePolicy {
    fun build(catalog: SignCatalog, progress: Map<String, ReviewProgress>, scope: SignScope, now: Instant): LearningQueue {
        val pool = catalog.select(scope)
        // Kotlin's stable sort preserves catalog order when review instants are equal.
        val due = pool.filter { progress[it.id]?.next?.let { next -> next <= now } == true }
            .sortedBy { progress.getValue(it.id).next }
        val unseen = pool.filter { it.id !in progress }
        val later = pool.filter { progress[it.id]?.next?.let { next -> next > now } == true }
            .sortedBy { progress.getValue(it.id).next }
        return LearningQueue((due + unseen + later).map { it.id },
            if (due.isEmpty() && unseen.isEmpty()) LearningMode.PRACTICE else LearningMode.LEARN, unseen.size)
    }
}

/** Pure transitions only. Durable transactions and operation receipts are Phase 4. */
class LearningRules(private val clock: Clock, private val ids: IdSource) {
    private fun changed(state: LearningSnapshot, progress: Map<String, ReviewProgress> = state.progress, session: LearningSession?): LearningSnapshot =
        LearningSnapshot(progress, session, Math.addExact(state.revision, 1))

    fun start(state: LearningSnapshot, catalog: SignCatalog, scope: SignScope): LearningSnapshot {
        val clean = reconcile(state, catalog)
        val queue = QueuePolicy.build(catalog, clean.progress, scope, clock.instant())
        require(queue.ids.isNotEmpty()) { "No signs available" }
        return changed(clean, session = LearningSession(ids.nextId(), scope, queue.ids, queue.mode))
    }

    fun restart(state: LearningSnapshot, catalog: SignCatalog, scope: SignScope): LearningSnapshot {
        val clean = reconcile(state, catalog)
        val old = clean.session
        if (old == null || old.scope != scope || old.status == SessionStatus.CLOSED) return start(clean, catalog, scope)
        val queue = QueuePolicy.build(catalog, clean.progress, scope, clock.instant())
        val allowed = queue.ids.toSet()
        val ordered = old.ids.filter { it in allowed } + queue.ids.filter { it !in old.ids }
        require(ordered.isNotEmpty()) { "No signs available" }
        return changed(clean, session = LearningSession(ids.nextId(), scope, ordered, queue.mode))
    }

    fun rate(state: LearningSnapshot, target: LearningTarget, rating: Rating, at: Instant = clock.instant()): LearningSnapshot {
        require(state.target() == target) { "Stale learning target" }
        val session = state.session!!
        val previous = state.progress[target.signId]
        val streak = if (rating == Rating.REVIEW_AGAIN) 0 else Math.addExact(previous?.streak ?: 0, 1)
        val delay = if (rating == Rating.REVIEW_AGAIN) Duration.ofMinutes(10) else Duration.ofDays(when (streak) {
            1 -> 1L; 2 -> 3L; 3 -> 7L; else -> 14L
        })
        val progress = ReviewProgress(streak, at.plus(delay), rating, Math.addExact(previous?.count ?: 0L, 1L))
        val cursor = session.cursor + 1
        return changed(state, state.progress + (target.signId to progress), session.copy(
            cursor = cursor, answers = session.answers + LearningAnswer(target.signId, rating),
            undo = UndoSnapshot(target.signId, previous, session.cursor),
            status = if (cursor == session.ids.size) SessionStatus.RESULT else SessionStatus.ACTIVE,
        ))
    }

    fun undo(state: LearningSnapshot): LearningSnapshot {
        val session = requireNotNull(state.session)
        require(session.status != SessionStatus.CLOSED)
        val undo = requireNotNull(session.undo) { "No answer to undo" }
        val progress = undo.previous?.let { state.progress + (undo.signId to it) } ?: (state.progress - undo.signId)
        return changed(state, progress, session.copy(cursor = undo.cursor, answers = session.answers.dropLast(1), undo = null, status = SessionStatus.ACTIVE))
    }

    fun skip(state: LearningSnapshot): LearningSnapshot {
        val target = state.target()
        val session = state.session!!
        val ids = session.ids.filterNot { it == target.signId }
        return changed(state, session = session.copy(ids = ids, excluded = session.excluded + target.signId,
            status = if (session.cursor == ids.size) SessionStatus.RESULT else SessionStatus.ACTIVE))
    }

    fun pause(state: LearningSnapshot): LearningSnapshot {
        val session = requireNotNull(state.session)
        return if (session.status == SessionStatus.ACTIVE) changed(state, session = session.copy(status = SessionStatus.PAUSED)) else state
    }

    fun close(state: LearningSnapshot): LearningSnapshot {
        val session = requireNotNull(state.session)
        return if (session.status != SessionStatus.CLOSED) changed(state, session = session.copy(status = SessionStatus.CLOSED)) else state
    }

    fun resume(state: LearningSnapshot, catalog: SignCatalog): LearningSnapshot {
        val expanded = expand(state, catalog)
        val session = requireNotNull(expanded.session) { "No resumable session" }
        require(session.status == SessionStatus.ACTIVE || session.status == SessionStatus.PAUSED)
        return if (session.status == SessionStatus.PAUSED) changed(expanded, session = session.copy(status = SessionStatus.ACTIVE)) else expanded
    }

    fun expand(state: LearningSnapshot, catalog: SignCatalog): LearningSnapshot {
        val clean = reconcile(state, catalog)
        val session = clean.session ?: return clean
        if (session.status == SessionStatus.CLOSED || session.status == SessionStatus.RESULT) return clean
        val included = session.ids.toSet() + session.excluded
        val now = clock.instant()
        val extra = QueuePolicy.build(catalog, clean.progress, session.scope, now).ids.filter { it !in included }
        if (extra.isEmpty()) return clean
        val mode = if (extra.any { clean.progress[it]?.next?.let { next -> next <= now } != false })
            LearningMode.LEARN else session.mode
        return changed(clean, session = session.copy(ids = session.ids + extra, mode = mode))
    }

    fun reconcile(state: LearningSnapshot, catalog: SignCatalog): LearningSnapshot {
        val active = catalog.signs.map { it.id }.toSet()
        val progress = state.progress.filterKeys { it in active }
        val old = state.session
        if (old == null) return if (progress == state.progress) state else changed(state, progress, null)
        val allowed = catalog.select(old.scope).map { it.id }.toSet()
        val completed = old.ids.take(old.cursor).filter { it in active }
        val remaining = old.ids.drop(old.cursor).filter { it in active && it in allowed }
        val ids = completed + remaining
        val excluded = old.excluded.filter { it in active }.toSet()
        val answers = old.answers.filter { it.signId in completed }
        val edited = ids != old.ids || excluded != old.excluded || progress != state.progress
        if (!edited) return state
        val session = if (ids.isEmpty() && (old.ids.isNotEmpty() || excluded.isEmpty())) null else old.copy(
            ids = ids, cursor = completed.size, answers = answers, excluded = excluded, undo = null,
            status = when {
                old.status == SessionStatus.CLOSED -> SessionStatus.CLOSED
                completed.size == ids.size -> SessionStatus.RESULT
                old.status == SessionStatus.PAUSED -> SessionStatus.PAUSED
                else -> SessionStatus.ACTIVE
            },
        )
        return changed(state, progress, session)
    }
}
