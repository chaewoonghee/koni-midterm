package com.koni.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koni.core.*
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class OfflineStudyUiState(
    val working: Boolean = false, val ready: Boolean = false, val cards: Int = 0,
    val bytes: Int = 0, val filename: String? = null, val error: String? = null, val saved: Boolean = false,
)

class OfflineStudyViewModel(
    private val builder: BuildOfflineStudyHtml,
    private val documents: OfflineDocumentPort,
    private val main: CoroutineDispatcher,
    private val clock: Clock,
    private val worker: CoroutineDispatcher = main,
) : ViewModel() {
    private val mutable = MutableStateFlow(OfflineStudyUiState())
    val state = mutable.asStateFlow()
    private var preparedHtml: String? = null

    suspend fun prepare(catalog: SignCatalog, language: AppLanguage, learning: LearningSnapshot, scope: OfflineStudyScope): String? {
        if (mutable.value.working) return null
        preparedHtml = null
        mutable.value = OfflineStudyUiState(working = true)
        return try {
            when (val result = withContext(worker) { builder(catalog, language, learning, scope) }) {
                OfflinePackResult.Empty -> { mutable.value = OfflineStudyUiState(error = "empty"); null }
                is OfflinePackResult.Ready -> {
                    preparedHtml = result.html
                    val filename = "koni-offline-${scope.name.lowercase()}-${LocalDate.now(clock.withZone(java.time.ZoneId.of("Asia/Seoul")))}.html"
                    mutable.value = OfflineStudyUiState(ready = true, cards = result.cardCount, bytes = result.byteCount, filename = filename)
                    filename
                }
            }
        } catch (cancelled: CancellationException) {
            mutable.value = OfflineStudyUiState(); throw cancelled
        } catch (_: Exception) {
            preparedHtml = null; mutable.value = OfflineStudyUiState(error = "build"); null
        }
    }

    fun cancel() { preparedHtml = null; mutable.value = OfflineStudyUiState(error = "cancelled") }

    fun save(uri: String?) {
        val html = preparedHtml ?: return
        if (uri == null) { cancel(); return }
        if (mutable.value.working) return
        mutable.value = mutable.value.copy(working = true, error = null, saved = false)
        viewModelScope.launch(main) {
            try {
                when (documents.write(uri, html)) {
                    OfflineWriteResult.Saved -> { preparedHtml = null; mutable.value = mutable.value.copy(working = false, ready = false, saved = true, error = null) }
                    OfflineWriteResult.Failed -> mutable.value = mutable.value.copy(working = false, ready = true, error = "save")
                }
            } catch (cancelled: CancellationException) {
                mutable.value = mutable.value.copy(working = false, ready = true); throw cancelled
            } catch (_: Exception) { mutable.value = mutable.value.copy(working = false, ready = true, error = "save") }
        }
    }
}
