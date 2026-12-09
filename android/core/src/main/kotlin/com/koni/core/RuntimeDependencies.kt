package com.koni.core

import kotlinx.coroutines.CoroutineDispatcher

fun interface RandomSource {
    fun nextInt(bound: Int): Int
}

fun interface IdSource {
    fun nextId(): String
}

data class ExecutionContexts(val io: CoroutineDispatcher, val computation: CoroutineDispatcher, val main: CoroutineDispatcher)
