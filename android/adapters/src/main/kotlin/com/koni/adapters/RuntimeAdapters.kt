package com.koni.adapters

import com.koni.core.IdSource
import com.koni.core.RandomSource
import java.util.Random
import java.util.UUID

class SystemRandomSource : RandomSource {
    private val random = Random()
    override fun nextInt(bound: Int): Int = random.nextInt(bound)
}

class SystemIdSource : IdSource {
    override fun nextId(): String = UUID.randomUUID().toString()
}
