package com.koni.adapters

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import androidx.test.platform.app.InstrumentationRegistry
import com.koni.core.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class PronunciationAdapterTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private class Focus : PlaybackFocus {
        var lost: (() -> Unit)? = null
        override fun acquire(onLost: () -> Unit): Boolean { lost = onLost; return true }
        override fun release() = Unit
    }
    @Test fun allBundledClipsAreDecodableAndOnePlaysWithoutMicrophonePermission() = runBlocking {
        val data = BundledCatalogAdapter(context.assets, Dispatchers.IO).load()
        val paths = data.signs.mapNotNull { it.audioPath }
        assertEquals(68, paths.size)
        assertEquals(32, data.signs.count { it.audioPath == null })
        paths.forEach { path -> context.assets.openFd("koni/files/$path").use { descriptor ->
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(descriptor.fileDescriptor, descriptor.startOffset, descriptor.length)
                assertTrue(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!.toLong() > 0)
            } finally { retriever.release() }
        } }
        assertEquals(PackageManager.PERMISSION_DENIED, context.checkSelfPermission(Manifest.permission.RECORD_AUDIO))
        val audio = AndroidPronunciation(context, Dispatchers.Main.immediate, Focus())
        try { assertEquals(SpeechResult.PLAYED, withTimeout(15_000) { audio.clip(paths[0]) }) } finally { audio.stop() }
    }
    @Test fun stopDuringPreparationReleasesPlaybackAndNextRequestCanPlay() = runBlocking {
        val sign = BundledCatalogAdapter(context.assets, Dispatchers.IO).load().signs.first { it.audioPath != null }
        val focus = Focus()
        val audio = AndroidPronunciation(context, Dispatchers.Main.immediate, focus)
        try {
            val first = async { audio.clip(sign.audioPath!!) }
            delay(30); audio.stop()
            assertEquals(SpeechResult.STOPPED, withTimeout(5_000) { first.await() })
            assertEquals(SpeechResult.PLAYED, withTimeout(15_000) { audio.clip(sign.audioPath!!) })
            assertEquals(SpeechResult.FAILED, audio.clip("audio/does-not-exist.wav"))
            val interrupted = async { audio.clip(sign.audioPath!!) }
            delay(30); focus.lost!!.invoke()
            assertEquals(SpeechResult.STOPPED, withTimeout(5_000) { interrupted.await() })
        } finally { audio.stop() }
    }
    @Test fun koreanVoiceEitherPlaysOfflineOrReportsMissingVoiceWithoutCrashing() = runBlocking {
        val audio = AndroidPronunciation(context, Dispatchers.Main.immediate, Focus())
        try {
            val result = withTimeout(30_000) { audio.korean("안녕하세요.") }
            assertTrue(result == SpeechResult.PLAYED || result == SpeechResult.UNAVAILABLE)
            android.util.Log.i("KoniAudioTest", "Offline Korean TTS: $result")
            Unit
        } finally { audio.stop() }
    }
}
