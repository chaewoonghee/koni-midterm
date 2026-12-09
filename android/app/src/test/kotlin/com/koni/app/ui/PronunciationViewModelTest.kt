package com.koni.app.ui

import com.koni.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PronunciationViewModelTest {
    private fun sign(id: String) = Sign(id, "약국", "places", false, "", "photo.jpg", true, emptyMap())
    private class Audio : PronunciationPort {
        var stops = 0
        val pending = mutableListOf<CompletableDeferred<SpeechResult>>()
        override suspend fun clip(path: String) = SpeechResult.FAILED
        override suspend fun korean(text: String): SpeechResult = CompletableDeferred<SpeechResult>().let { pending += it; it.await() }
        override fun stop() { stops++ }
    }
    @Test fun rapidPlayAndStopCannotPublishAnOldPlaybackResult() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val audio = Audio(); val vm = PronunciationViewModel(audio, PlayPronunciation(audio), Dispatchers.Main)
            vm.play(sign("a")); runCurrent(); vm.play(sign("b")); runCurrent()
            audio.pending[0].complete(SpeechResult.UNAVAILABLE); runCurrent()
            assertEquals("b", vm.state.value.signId); assertTrue(vm.state.value.playing); assertNull(vm.state.value.error)
            vm.stop(); audio.pending[1].complete(SpeechResult.PLAYED); advanceUntilIdle()
            assertFalse(vm.state.value.playing); assertNull(vm.state.value.signId); assertNull(vm.state.value.error)
            assertTrue(audio.stops >= 2)
        } finally { Dispatchers.resetMain() }
    }
    @Test fun unavailableKoreanVoiceIsShownAndNextPlaybackCanRecover() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val audio = Audio(); val vm = PronunciationViewModel(audio, PlayPronunciation(audio), Dispatchers.Main)
            vm.play(sign("a")); runCurrent(); audio.pending[0].complete(SpeechResult.UNAVAILABLE); advanceUntilIdle()
            assertEquals(SpeechResult.UNAVAILABLE, vm.state.value.error)
            vm.play(sign("a")); runCurrent(); audio.pending[1].complete(SpeechResult.PLAYED); advanceUntilIdle()
            assertNull(vm.state.value.error); assertFalse(vm.state.value.playing)
        } finally { Dispatchers.resetMain() }
    }
}
