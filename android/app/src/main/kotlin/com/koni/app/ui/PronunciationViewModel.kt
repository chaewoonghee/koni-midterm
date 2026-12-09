package com.koni.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koni.core.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PronunciationUiState(val signId: String? = null, val playing: Boolean = false, val error: SpeechResult? = null)
class PronunciationViewModel(private val audio: PronunciationPort, private val pronounce: PlayPronunciation,
    private val main: CoroutineDispatcher) : ViewModel() {
    private val mutable = MutableStateFlow(PronunciationUiState())
    val state = mutable.asStateFlow()
    private var job: Job? = null
    private var generation = 0L
    fun play(sign: Sign) {
        stop(); val token = generation
        mutable.value = PronunciationUiState(sign.id, playing = true)
        job = viewModelScope.launch(main) {
            try {
                val result = pronounce(sign)
                if (generation == token) mutable.value = PronunciationUiState(sign.id, error = result.takeIf { it == SpeechResult.FAILED || it == SpeechResult.UNAVAILABLE })
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { if (generation == token) mutable.value = PronunciationUiState(sign.id, error = SpeechResult.FAILED) }
        }
    }
    fun playText(text: String) {
        if (text.isBlank()) return
        stop(); val token = generation
        mutable.value = PronunciationUiState(text, playing = true)
        job = viewModelScope.launch(main) {
            try {
                val result = audio.korean(text)
                if (generation == token) mutable.value = PronunciationUiState(text, error = result.takeIf { it == SpeechResult.FAILED || it == SpeechResult.UNAVAILABLE })
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { if (generation == token) mutable.value = PronunciationUiState(text, error = SpeechResult.FAILED) }
        }
    }
    fun stop() { generation++; job?.cancel(); job = null; audio.stop(); mutable.value = PronunciationUiState() }
    override fun onCleared() { stop() }
}
