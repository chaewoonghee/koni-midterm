package com.koni.testkit

import com.koni.core.ApplicationInfo
import com.koni.core.ApplicationInfoPort
import com.koni.core.IdSource
import com.koni.core.RandomSource
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Random
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

class MutableClock private constructor(
    private val time: AtomicReference<Instant>,
    private val clockZone: ZoneId,
) : Clock() {
    constructor(initial: Instant, zone: ZoneId = ZoneOffset.UTC) : this(AtomicReference(initial), zone)
    override fun instant(): Instant = time.get()
    override fun getZone(): ZoneId = clockZone
    override fun withZone(zone: ZoneId): Clock = MutableClock(time, zone)
    fun advance(duration: Duration) { time.updateAndGet { it.plus(duration) } }
}

class SeededRandomSource(seed: Long) : RandomSource {
    private val random = Random(seed)
    override fun nextInt(bound: Int): Int = random.nextInt(bound)
}

class SequenceIdSource(private val prefix: String = "test") : IdSource {
    private val counter = AtomicLong()
    override fun nextId(): String = "$prefix-${counter.incrementAndGet()}"
}

class FakeApplicationInfoPort(var info: ApplicationInfo = ApplicationInfo("test", "test", 1)) : ApplicationInfoPort {
    override fun read(): ApplicationInfo = info
}
