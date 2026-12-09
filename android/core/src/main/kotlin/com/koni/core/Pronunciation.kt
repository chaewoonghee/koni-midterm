package com.koni.core

import kotlinx.coroutines.CancellationException

enum class SpeechResult { PLAYED, FAILED, UNAVAILABLE, STOPPED }
interface PronunciationPort {
    suspend fun clip(path: String): SpeechResult
    suspend fun korean(text: String): SpeechResult
    fun stop()
}
class PlayPronunciation(private val audio: PronunciationPort) {
    suspend operator fun invoke(sign: Sign): SpeechResult {
        sign.audioPath?.let { path ->
            when (val result = safely { audio.clip(path) }) {
                SpeechResult.PLAYED, SpeechResult.STOPPED -> return result
                else -> Unit
            }
        }
        return safely { audio.korean(sign.ko) }
    }
    private suspend fun safely(action: suspend () -> SpeechResult): SpeechResult = try { action() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { SpeechResult.FAILED }
}
