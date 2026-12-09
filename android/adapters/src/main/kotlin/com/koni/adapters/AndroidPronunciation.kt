package com.koni.adapters

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.koni.core.*
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

interface PlaybackFocus {
    fun acquire(onLost: () -> Unit): Boolean
    fun release()
}
private class AndroidPlaybackFocus(context: Context) : PlaybackFocus {
    private val manager = context.getSystemService(AudioManager::class.java)
    private var request: AudioFocusRequest? = null
    override fun acquire(onLost: () -> Unit): Boolean {
        release()
        val next = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(speechAttributes()).setOnAudioFocusChangeListener({ if (it < 0) onLost() }, Handler(Looper.getMainLooper())).build()
        request = next
        return manager.requestAudioFocus(next) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }
    override fun release() { request?.let { manager.abandonAudioFocusRequest(it) }; request = null }
}
private fun speechAttributes() = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

/** All SDK state belongs to Main. A token fences late prepare/TTS/focus callbacks from a newer request. */
class AndroidPronunciation(context: Context, private val main: CoroutineDispatcher,
    private val focus: PlaybackFocus = AndroidPlaybackFocus(context.applicationContext)) : PronunciationPort {
    private val context = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private var generation = 0L
    private var completion: ((SpeechResult) -> Unit)? = null
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private fun release() {
        player?.let { runCatching { it.release() } }; player = null
        tts?.let { runCatching { it.stop() }; runCatching { it.shutdown() } }; tts = null
        runCatching { focus.release() }
    }
    private fun complete(token: Long, result: SpeechResult) {
        if (token != generation) return
        generation++
        val callback = completion; completion = null
        release(); callback?.invoke(result)
    }
    private fun halt() {
        generation++
        val callback = completion; completion = null
        release(); callback?.invoke(SpeechResult.STOPPED)
    }
    override fun stop() {
        if (Looper.myLooper() == Looper.getMainLooper()) halt() else handler.post { halt() }
    }
    override suspend fun clip(path: String): SpeechResult = withContext(main) {
        withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine { continuation ->
                halt(); val token = generation
                completion = { if (continuation.isActive) continuation.resume(it) }
                continuation.invokeOnCancellation { handler.post { if (generation == token) halt() } }
                try {
                    require(path.length <= 512 && !path.contains("..") && !path.startsWith('/'))
                    if (!focus.acquire { handler.post { complete(token, SpeechResult.STOPPED) } }) {
                        complete(token, SpeechResult.UNAVAILABLE); return@suspendCancellableCoroutine
                    }
                    val media = MediaPlayer(); player = media
                    media.setAudioAttributes(speechAttributes())
                    context.assets.openFd("koni/files/$path").use { media.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                    media.setOnPreparedListener { if (generation == token) {
                        try { it.start() } catch (_: Exception) { complete(token, SpeechResult.FAILED) }
                    } }
                    media.setOnCompletionListener { complete(token, SpeechResult.PLAYED) }
                    media.setOnErrorListener { _, _, _ -> complete(token, SpeechResult.FAILED); true }
                    media.prepareAsync()
                } catch (_: Exception) { complete(token, SpeechResult.FAILED) }
            }
        } ?: SpeechResult.FAILED
    }
    override suspend fun korean(text: String): SpeechResult = withContext(main) {
        withTimeoutOrNull(20_000) {
            suspendCancellableCoroutine { continuation ->
                halt(); val token = generation
                completion = { if (continuation.isActive) continuation.resume(it) }
                continuation.invokeOnCancellation { handler.post { if (generation == token) halt() } }
                try {
                    if (text.isBlank() || !focus.acquire { handler.post { complete(token, SpeechResult.STOPPED) } }) {
                        complete(token, SpeechResult.UNAVAILABLE); return@suspendCancellableCoroutine
                    }
                    tts = TextToSpeech(context) { status -> handler.post {
                        if (generation != token) return@post
                        val speech = tts ?: return@post complete(token, SpeechResult.UNAVAILABLE)
                        try {
                            if (status != TextToSpeech.SUCCESS || speech.isLanguageAvailable(Locale.KOREAN) < 0) {
                                complete(token, SpeechResult.UNAVAILABLE); return@post
                            }
                            speech.setLanguage(Locale.KOREAN)
                            val offlineVoice = speech.voices?.firstOrNull { it.locale.language == "ko" && !it.isNetworkConnectionRequired }
                            if (offlineVoice == null) { complete(token, SpeechResult.UNAVAILABLE); return@post }
                            if (speech.setVoice(offlineVoice) != TextToSpeech.SUCCESS) { complete(token, SpeechResult.UNAVAILABLE); return@post }
                            speech.setAudioAttributes(speechAttributes())
                            speech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                override fun onStart(utteranceId: String?) = Unit
                                override fun onDone(utteranceId: String?) { handler.post { complete(token, SpeechResult.PLAYED) } }
                                @Deprecated("SDK callback")
                                override fun onError(utteranceId: String?) { handler.post { complete(token, SpeechResult.FAILED) } }
                            })
                            if (speech.speak(text, TextToSpeech.QUEUE_FLUSH, null, token.toString()) != TextToSpeech.SUCCESS) complete(token, SpeechResult.FAILED)
                        } catch (_: Exception) { complete(token, SpeechResult.UNAVAILABLE) }
                    } }
                } catch (_: Exception) { complete(token, SpeechResult.UNAVAILABLE) }
            }
        } ?: SpeechResult.UNAVAILABLE
    }
}
