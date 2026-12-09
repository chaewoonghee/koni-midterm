package com.koni.adapters

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** A silent indoor GPS must not prevent a fresh network fix from winning. */
internal suspend fun <T> requestCurrentFromProviders(providers: List<String>, request: suspend (String) -> T): T = coroutineScope {
    require(providers.isNotEmpty())
    val replies = Channel<Result<T>>(providers.size)
    val jobs = providers.distinct().map { provider -> launch {
        try { replies.send(Result.success(request(provider))) }
        catch (timeout: TimeoutCancellationException) { replies.send(Result.failure(timeout)) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { replies.send(Result.failure(error)) }
    } }
    try {
        var failure: Throwable? = null
        repeat(jobs.size) {
            val result = replies.receive()
            if (result.isSuccess) return@coroutineScope result.getOrThrow()
            failure = result.exceptionOrNull()
        }
        throw (failure ?: IllegalStateException("No location provider returned a fix"))
    } finally { jobs.forEach { it.cancel() }; replies.cancel() }
}
