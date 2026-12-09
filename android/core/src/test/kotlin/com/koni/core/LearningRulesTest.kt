package com.koni.core

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class LearningRulesTest {
    private val now = Instant.parse("2026-10-21T03:00:00Z")
    private val catalog = fixtureCatalog()
    private var sequence = 0
    private val rules = LearningRules(Clock.fixed(now, ZoneOffset.UTC), IdSource { "session-${++sequence}" })
    private fun progress(at: Instant, streak: Int = 1, count: Long = 1) = ReviewProgress(streak, at, Rating.KNOWN, count)
    private fun started() = rules.start(LearningSnapshot(), catalog, SignScope.ALL)
    private fun rate(state: LearningSnapshot, rating: Rating, at: Instant = now) = rules.rate(state, state.target(), rating, at)

    @Test fun `due inclusive then unseen then future with catalog stable ties`() {
        val state = LearningSnapshot(progress = mapOf(
            "s0" to progress(now.plusSeconds(1)), "s1" to progress(now),
            "s2" to progress(now.minusSeconds(1)), "s3" to progress(now.minusSeconds(1)),
            "s4" to progress(now.plusSeconds(1)),
        ))
        val queue = QueuePolicy.build(catalog, state.progress, SignScope.ALL, now)
        assertEquals(listOf("s2", "s3", "s1"), queue.ids.take(3))
        assertEquals(listOf("s0", "s4"), queue.ids.takeLast(2))
        assertEquals(95, queue.newCount)
        assertEquals(100, queue.ids.distinct().size)
        assertEquals(LearningMode.LEARN, queue.mode)
    }

    @Test fun `all five categories and brands include entire scope without ten card cap`() {
        for (scope in SignScope.entries) {
            val state = rules.start(LearningSnapshot(), catalog, scope)
            assertEquals(catalog.select(scope).map { it.id }.toSet(), state.session!!.ids.toSet())
            assertEquals(catalog.select(scope).size, state.session!!.ids.size)
        }
        assertEquals(100, started().session!!.ids.size)
        assertEquals(16, rules.start(LearningSnapshot(), catalog, SignScope.BRANDS).session!!.ids.size)
    }

    @Test fun `future only is practice and empty category cannot start`() {
        val known = catalog.signs.associate { it.id to progress(now.plusSeconds(60)) }
        val state = rules.start(LearningSnapshot(progress = known), catalog, SignScope.ALL)
        assertEquals(LearningMode.PRACTICE, state.session!!.mode)
        val singleCategory = catalog.copy(signs = catalog.signs.map { it.copy(category = "food") })
        assertTrue(QueuePolicy.build(singleCategory, emptyMap(), SignScope.SHOPS, now).ids.isEmpty())
        assertTrue(runCatching { rules.start(LearningSnapshot(), singleCategory, SignScope.SHOPS) }.isFailure)
    }

    @Test fun `review again resets streak and schedules ten minutes without reveal condition`() {
        val before = rules.start(LearningSnapshot(progress = mapOf("s0" to progress(now, 5, 7))), catalog, SignScope.ALL)
        val after = rate(before, Rating.REVIEW_AGAIN)
        assertEquals(ReviewProgress(0, now.plusSeconds(600), Rating.REVIEW_AGAIN, 8), after.progress.getValue("s0"))
        assertEquals(0, before.session!!.cursor)
        assertEquals(1, after.session!!.cursor)
    }

    @Test fun `known schedules one three seven fourteen days including practice`() {
        var state = LearningSnapshot()
        for (days in listOf(1L, 3L, 7L, 14L, 14L)) {
            state = rules.start(state, catalog, SignScope.ALL)
            // Isolate the same sign as the current card even when queue order changes.
            state = state.copy(session = state.session!!.copy(ids = listOf("s0")))
            state = rate(state, Rating.KNOWN)
            assertEquals(now.plus(Duration.ofDays(days)), state.progress.getValue("s0").next)
        }
        val practice = rules.start(state.copy(progress = catalog.signs.associate { it.id to progress(now.plusSeconds(999)) }), catalog, SignScope.ALL)
        assertEquals(LearningMode.PRACTICE, practice.session!!.mode)
        val practiced = rate(practice, Rating.REVIEW_AGAIN)
        assertEquals(now.plusSeconds(600), practiced.progress.getValue(practice.session!!.ids.first()).next)
    }

    @Test fun `schedules match golden cases computed by the unchanged web model`() {
        val resource = requireNotNull(javaClass.getResourceAsStream("/learning-reference.tsv"))
        resource.bufferedReader(Charsets.UTF_8).use { reader ->
            for (line in reader.readLines().drop(1)) {
                val fields = line.split('\t')
                val oldStreak = fields[0].toInt()
                val prior = if (oldStreak < 0) emptyMap() else mapOf("s0" to ReviewProgress(oldStreak, now,
                    if (oldStreak == 0) Rating.REVIEW_AGAIN else Rating.KNOWN, fields[1].toLong()))
                val state = rules.start(LearningSnapshot(progress = prior), catalog, SignScope.ALL)
                    .let { it.copy(session = it.session!!.copy(ids = listOf("s0"))) }
                val actual = rate(state, Rating.valueOf(fields[2])).progress.getValue("s0")
                assertEquals(now.plusSeconds(fields[3].toLong()), actual.next)
                assertEquals(fields[4].toInt(), actual.streak)
                assertEquals(fields[5].toLong(), actual.count)
            }
        }
    }

    @Test fun `closed sessions are not expanded rated or reopened by accidental commands`() {
        val closed = rules.close(rate(started(), Rating.KNOWN))
        assertEquals(closed, rules.expand(closed, catalog))
        assertTrue(runCatching { closed.target() }.isFailure)
        assertTrue(runCatching { rules.undo(closed) }.isFailure)
        assertTrue(runCatching { rules.resume(closed, catalog) }.isFailure)
        assertEquals(closed.progress, rules.start(closed, catalog, SignScope.ALL).progress)
    }

    @Test fun `undo removes a newly created row and restores existing row exactly`() {
        for (old in listOf(null, progress(now.minusSeconds(10), 3, 9))) {
            val initial = LearningSnapshot(progress = old?.let { mapOf("s0" to it) } ?: emptyMap())
            val before = rules.start(initial, catalog, SignScope.ALL)
            val after = rules.undo(rate(before, Rating.KNOWN))
            assertEquals(before.progress, after.progress)
            assertEquals(before.session!!.cursor, after.session!!.cursor)
            assertEquals(before.session!!.answers, after.session!!.answers)
            assertNull(after.session!!.undo)
            assertTrue(runCatching { rules.undo(after) }.isFailure)
        }
    }

    @Test fun `last card result undo reopens and rerating has a newer target revision`() {
        val first = started().let { it.copy(session = it.session!!.copy(ids = listOf("s0"))) }
        val oldTarget = first.target()
        val result = rate(first, Rating.KNOWN)
        assertEquals(SessionStatus.RESULT, result.session!!.status)
        val undone = rules.undo(result)
        assertEquals(SessionStatus.ACTIVE, undone.session!!.status)
        assertTrue(undone.target().revision > oldTarget.revision)
        assertTrue(runCatching { rules.rate(undone, oldTarget, Rating.KNOWN) }.isFailure)
        assertEquals(1L, rate(undone, Rating.KNOWN).progress.getValue("s0").count)
    }

    @Test fun `stale target or wrong session never rates the next card`() {
        val before = started()
        val after = rate(before, Rating.KNOWN)
        assertTrue(runCatching { rules.rate(after, before.target(), Rating.KNOWN) }.isFailure)
        assertTrue(runCatching { rules.rate(before, before.target().copy(sessionId = "other"), Rating.KNOWN) }.isFailure)
        assertEquals(1, after.progress.size)
    }

    @Test fun `skips exclude broken photos without changing progress including all skipped`() {
        var state = started()
        repeat(100) { state = rules.skip(state) }
        assertEquals(SessionStatus.RESULT, state.session!!.status)
        assertEquals(100, state.session!!.excluded.size)
        assertTrue(state.progress.isEmpty())
        assertTrue(state.session!!.answers.isEmpty())
        assertTrue(runCatching { rules.skip(state) }.isFailure)
    }

    @Test fun `pause and resume preserve answers and undo while legacy ten cards expand once`() {
        var state = started().let { it.copy(session = it.session!!.copy(ids = it.session!!.ids.take(10))) }
        state = rules.pause(rules.skip(rate(state, Rating.KNOWN)))
        val old = state
        val expanded = rules.expand(state, catalog)
        assertEquals(99, expanded.session!!.ids.size)
        assertEquals(old.session!!.ids, expanded.session!!.ids.take(old.session!!.ids.size))
        assertEquals(old.session!!.answers, expanded.session!!.answers)
        assertEquals(old.session!!.undo, expanded.session!!.undo)
        assertEquals(SessionStatus.PAUSED, expanded.session!!.status)
        assertEquals(expanded, rules.expand(expanded, catalog))
        val resumed = rules.resume(expanded, catalog)
        assertEquals(SessionStatus.ACTIVE, resumed.session!!.status)
        assertEquals(expanded.progress, resumed.progress)
        assertEquals(expanded.session!!.cursor, resumed.session!!.cursor)
    }

    @Test fun `expanding an old practice session with unseen cards changes it to learning`() {
        val small = catalog.copy(signs = catalog.signs.take(10))
        val history = small.signs.associate { it.id to progress(now.plusSeconds(60)) }
        val before = rules.pause(rules.start(LearningSnapshot(progress = history), small, SignScope.ALL))
        assertEquals(LearningMode.PRACTICE, before.session!!.mode)
        val expanded = rules.expand(before, catalog)
        assertEquals(100, expanded.session!!.ids.size)
        assertEquals(LearningMode.LEARN, expanded.session!!.mode)
        assertEquals(before.progress, expanded.progress)
    }

    @Test fun `restart preserves accumulated history and clears exclusions and previous undo`() {
        val before = rules.pause(rules.skip(rate(started(), Rating.KNOWN)))
        val after = rules.restart(before, catalog, SignScope.ALL)
        assertEquals(before.progress, after.progress)
        assertNotEquals(before.session!!.id, after.session!!.id)
        assertEquals(100, after.session!!.ids.size)
        assertEquals(0, after.session!!.cursor)
        assertTrue(after.session!!.excluded.isEmpty())
        assertTrue(after.session!!.answers.isEmpty())
        assertNull(after.session!!.undo)
    }

    @Test fun `retired completed current and remaining ids are reconciled without corrupting cursor`() {
        val base = rate(rate(started(), Rating.KNOWN), Rating.REVIEW_AGAIN)
        for (removed in listOf("s0", "s2", "s99")) {
            val changed = catalog.copy(signs = catalog.signs.filter { it.id != removed }, dailyIds = (10..16).map { "s$it" })
            val after = rules.reconcile(base, changed)
            assertFalse(after.progress.containsKey(removed))
            assertFalse(after.session!!.ids.contains(removed))
            assertEquals(if (removed == "s0") 1 else 2, after.session!!.cursor)
            assertEquals(after.session!!.ids.take(after.session!!.cursor), after.session!!.answers.map { it.signId })
            assertNull(after.session!!.undo)
            assertEquals(after, rules.reconcile(after, changed))
        }
    }

    @Test fun `all retired releases session but keeps unrelated active history`() {
        val before = rate(started(), Rating.KNOWN).let { it.copy(session = it.session!!.copy(ids = listOf("s0"), status = SessionStatus.RESULT)) }
        val changed = catalog.copy(signs = catalog.signs.drop(1), dailyIds = (10..16).map { "s$it" })
        val after = rules.reconcile(before, changed)
        assertNull(after.session)
        assertTrue(after.progress.isEmpty())
    }

    @Test fun `category changes keep completed answers but filter pending mismatched cards`() {
        val before = rate(rules.start(LearningSnapshot(), catalog, SignScope.FOOD), Rating.KNOWN)
        val changed = catalog.copy(signs = catalog.signs.map { if (it.id in setOf("s0", "s5")) it.copy(category = "shops") else it })
        val after = rules.expand(before, changed)
        assertEquals("s0", after.session!!.ids.first())
        assertFalse(after.session!!.ids.drop(after.session!!.cursor).contains("s5"))
        assertEquals(before.progress, after.progress)
    }

    @Test fun `clock and timezone changes affect queries without rewriting recorded instants`() {
        val state = rate(started(), Rating.REVIEW_AGAIN)
        val frozen = state.progress
        val clockA = Clock.fixed(now.plusSeconds(600), ZoneOffset.ofHours(-8))
        val clockB = clockA.withZone(ZoneOffset.ofHours(9))
        assertEquals(QueuePolicy.build(catalog, frozen, SignScope.ALL, clockA.instant()), QueuePolicy.build(catalog, frozen, SignScope.ALL, clockB.instant()))
        assertEquals("s0", QueuePolicy.build(catalog, frozen, SignScope.ALL, clockA.instant()).ids.first())
        assertEquals(frozen, state.progress)
        assertEquals("s1", QueuePolicy.build(catalog, frozen, SignScope.ALL, now.minusSeconds(1)).ids.first())
    }

    @Test fun `invalid progress session and numeric overflow are rejected without mutation`() {
        assertTrue(runCatching { ReviewProgress(-1, now, Rating.KNOWN, 1) }.isFailure)
        assertTrue(runCatching { ReviewProgress(0, now, Rating.KNOWN, 0) }.isFailure)
        val valid = started()
        assertTrue(runCatching { valid.session!!.copy(cursor = 1) }.isFailure)
        assertTrue(runCatching { valid.session!!.copy(ids = listOf("s0", "s0")) }.isFailure)
        val saturated = rules.start(LearningSnapshot(progress = mapOf("s0" to progress(now, 1, Long.MAX_VALUE))), catalog, SignScope.ALL)
        assertTrue(runCatching { rate(saturated, Rating.KNOWN) }.isFailure)
        assertEquals(Long.MAX_VALUE, saturated.progress.getValue("s0").count)
    }

    @Test fun `seeded action sequences preserve cursor answers exclusion and snapshot invariants`() {
        repeat(20) { seed ->
            val random = java.util.Random(seed.toLong())
            var state = started()
            repeat(150) {
                val old = state
                val session = state.session!!
                val frozen = old.copy(progress = old.progress.toMap(), session = session.copy(
                    ids = session.ids.toList(), answers = session.answers.toList(), excluded = session.excluded.toSet()))
                state = when {
                    session.undo != null && random.nextInt(4) == 0 -> rules.undo(state)
                    session.status == SessionStatus.RESULT -> rules.restart(state, catalog, SignScope.ALL)
                    random.nextInt(5) == 0 -> rules.skip(state)
                    random.nextBoolean() -> rate(state, Rating.KNOWN)
                    else -> rate(state, Rating.REVIEW_AGAIN)
                }
                assertTrue(state.revision > old.revision)
                assertEquals(state.session!!.cursor, state.session!!.answers.size)
                assertEquals(state.session!!.ids.take(state.session!!.cursor), state.session!!.answers.map { it.signId })
                assertTrue(state.session!!.ids.intersect(state.session!!.excluded).isEmpty())
                assertEquals(frozen, old)
            }
        }
    }
}

internal fun fixtureCatalog(): SignCatalog {
    val signs = List(100) { i -> Sign("s$i", "표현$i", SignScope.categories[i % 5].category!!, i < 16,
        "reading", "photo.jpg", true, mapOf(AppLanguage.EN to SignTranslation("Meaning", "Context", "Tip"))) }
    return SignCatalog(signs, signs.take(7).map { it.id }, emptyMap())
}
