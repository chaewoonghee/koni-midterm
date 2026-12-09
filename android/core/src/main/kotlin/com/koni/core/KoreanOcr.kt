package com.koni.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import kotlin.math.min

data class OcrRequest(
    val photoId: PhotoId,
    val image: ImageRef,
    val width: Int,
    val height: Int,
    val region: SignRegion? = null,
    val adjustment: PhotoAdjustment = PhotoAdjustment.DEFAULT,
) {
    init { require(width > 0 && height > 0) }
}

data class OcrCandidate(val text: String, val region: SignRegion, val confidence: Float?) {
    init { require(text.isNotBlank() && confidence?.let { it.isFinite() && it in 0f..1f } != false) }
    val uncertain: Boolean get() = confidence == null || confidence < REVIEW_CONFIDENCE

    companion object { const val REVIEW_CONFIDENCE = 0.65f }
}

sealed interface OcrResult {
    data class Candidates(val items: List<OcrCandidate>) : OcrResult { init { require(items.isNotEmpty()) } }
    data object NoText : OcrResult
    data object RegionTooLarge : OcrResult
    data object TimedOut : OcrResult
    data object Failed : OcrResult
}

fun interface KoreanOcrPort { suspend fun recognize(request: OcrRequest): List<OcrCandidate> }

/** Time-bounded OCR boundary. Cancellation is always propagated; SDK failures stay distinct from no text. */
class RecognizeKoreanText(
    private val ocr: KoreanOcrPort,
    private val timeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS,
    private val selectedRegionTimeoutMillis: Long = SELECTED_REGION_TIMEOUT_MILLIS,
) {
    init { require(timeoutMillis > 0 && selectedRegionTimeoutMillis > 0) }

    suspend operator fun invoke(request: OcrRequest): OcrResult {
        if (request.region?.let { it.width * it.height > MAX_REGION_AREA } == true) return OcrResult.RegionTooLarge
        return try {
            val requestTimeout = if (request.region == null) timeoutMillis else min(timeoutMillis, selectedRegionTimeoutMillis)
            val recognized = withTimeout(requestTimeout) { ocr.recognize(request) }.filter { it.text.isNotBlank() }
            val vertical = recognized.count { it.region.height > it.region.width } > recognized.size / 2
            val candidates = if (vertical) recognized.sortedWith(compareByDescending<OcrCandidate> { it.region.x }.thenBy { it.region.y })
                else recognized.sortedWith(compareBy<OcrCandidate>({ it.region.y }, { it.region.x }))
            if (candidates.isEmpty()) OcrResult.NoText else OcrResult.Candidates(candidates)
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
            OcrResult.TimedOut
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            OcrResult.Failed
        }
    }

    companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 120_000L
        const val SELECTED_REGION_TIMEOUT_MILLIS = 60_000L
        const val MAX_REGION_AREA = 0.60
    }
}
