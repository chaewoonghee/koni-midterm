package com.koni.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class PronunciationTest {
    private val sign = Sign("sign", "약국", "places", false, "yak-guk", "photo.jpg", true,
        mapOf(AppLanguage.EN to SignTranslation("Pharmacy", "", "")), audioPath = "audio/sign.wav")
    private class RecordingAudio : PronunciationPort {
        val calls = mutableListOf<String>()
        var clip = SpeechResult.PLAYED
        var tts = SpeechResult.PLAYED
        var cancelled = false
        override suspend fun clip(path: String): SpeechResult { calls += "clip:$path"; if (cancelled) throw CancellationException(); return clip }
        override suspend fun korean(text: String): SpeechResult { calls += "ko:$text"; return tts }
        override fun stop() { calls += "stop" }
    }
    @Test fun bundledClipIsPreferredWithoutSynthesizingAgain() = runBlocking {
        val audio = RecordingAudio()
        assertEquals(SpeechResult.PLAYED, PlayPronunciation(audio)(sign))
        assertEquals(listOf("clip:audio/sign.wav"), audio.calls)
    }
    @Test fun missingOrBrokenClipFallsBackOnlyToKoreanText() = runBlocking {
        for (result in listOf(SpeechResult.FAILED, SpeechResult.UNAVAILABLE)) {
            val audio = RecordingAudio().apply { clip = result }
            assertEquals(SpeechResult.PLAYED, PlayPronunciation(audio)(sign))
            assertEquals(listOf("clip:audio/sign.wav", "ko:약국"), audio.calls)
        }
        val audio = RecordingAudio().apply { tts = SpeechResult.UNAVAILABLE }
        assertEquals(SpeechResult.UNAVAILABLE, PlayPronunciation(audio)(sign.copy(audioPath = null)))
        assertEquals(listOf("ko:약국"), audio.calls)
    }
    @Test fun stoppedOrCancelledPlaybackNeverStartsAFallbackVoice() = runBlocking {
        val stopped = RecordingAudio().apply { clip = SpeechResult.STOPPED }
        assertEquals(SpeechResult.STOPPED, PlayPronunciation(stopped)(sign))
        assertEquals(1, stopped.calls.size)
        val cancelled = RecordingAudio().apply { this.cancelled = true }
        try { PlayPronunciation(cancelled)(sign); fail("Cancellation must propagate") } catch (_: CancellationException) { }
        assertEquals(1, cancelled.calls.size)
    }
}
