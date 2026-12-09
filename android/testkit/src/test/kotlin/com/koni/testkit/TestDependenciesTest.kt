package com.koni.testkit

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class TestDependenciesTest {
    @Test fun `clock advances only when the test asks`() {
        val start = Instant.parse("2026-10-21T00:00:00Z")
        val clock = MutableClock(start)
        assertEquals(start, clock.instant())
        clock.advance(Duration.ofMinutes(10))
        assertEquals(start.plusSeconds(600), clock.instant())
    }

    @Test fun `same seed produces reproducible randomness`() {
        val first = SeededRandomSource(42)
        val second = SeededRandomSource(42)
        assertEquals(List(20) { first.nextInt(100) }, List(20) { second.nextInt(100) })
    }

    @Test fun `ids are unique within a test and reproducible across fixtures`() {
        val first = SequenceIdSource("command")
        val a = first.nextId()
        assertNotEquals(a, first.nextId())
        assertEquals(a, SequenceIdSource("command").nextId())
    }
}
