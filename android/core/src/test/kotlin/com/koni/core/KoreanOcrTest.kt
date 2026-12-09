package com.koni.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.launch

class KoreanOcrTest {
    private val request = OcrRequest(PhotoId("photo-a"), ImageRef("/tmp/photo.jpg"), 1200, 800)
    private fun candidate(text: String, top: Double, confidence: Float? = .9f) = OcrCandidate(text, SignRegion(.1, top, .5, .1), confidence)

    @Test fun sortsByReadingPositionAndFlagsMissingOrLowConfidenceForReview() = runBlocking {
        val useCase = RecognizeKoreanText(KoreanOcrPort { listOf(candidate("아래", .7), candidate("위", .1, .2f), candidate("중간", .4, null)) })
        val result = useCase(request) as OcrResult.Candidates
        assertEquals(listOf("위", "중간", "아래"), result.items.map { it.text })
        assertTrue(result.items[0].uncertain)
        assertTrue(result.items[1].uncertain)
        assertTrue(!result.items[2].uncertain)
    }

    @Test fun noTextIsNotReportedAsSuccess() = runBlocking {
        assertEquals(OcrResult.NoText, RecognizeKoreanText(KoreanOcrPort { emptyList() })(request))
    }

    @Test fun verticalCandidatesUseRightToLeftColumnOrder() = runBlocking {
        val rows = listOf(
            OcrCandidate("왼쪽", SignRegion(.2, .1, .08, .3), .9f),
            OcrCandidate("오른쪽", SignRegion(.7, .1, .08, .3), .9f),
        )
        val result = RecognizeKoreanText(KoreanOcrPort { rows })(request) as OcrResult.Candidates
        assertEquals(listOf("오른쪽", "왼쪽"), result.items.map { it.text })
    }

    @Test fun timeoutIsReportedAndFailuresAreContained() = runBlocking {
        val pending = CompletableDeferred<List<OcrCandidate>>()
        assertEquals(OcrResult.TimedOut, RecognizeKoreanText(KoreanOcrPort { pending.await() }, 50)(request))
        assertEquals(OcrResult.Failed, RecognizeKoreanText(KoreanOcrPort { error("decoder") })(request))
    }

    @Test fun selectedRegionUsesItsShorterTimeout() = runBlocking {
        val selected = request.copy(region = SignRegion(.1, .2, .3, .2))
        val pending = CompletableDeferred<List<OcrCandidate>>()
        val useCase = RecognizeKoreanText(KoreanOcrPort { pending.await() }, timeoutMillis = 1_000, selectedRegionTimeoutMillis = 30)
        assertEquals(OcrResult.TimedOut, useCase(selected))
    }

    @Test fun callerCancellationIsNotConvertedToAnOcrError() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val job = launch { RecognizeKoreanText(KoreanOcrPort { started.complete(Unit); CompletableDeferred<List<OcrCandidate>>().await() })(request) }
        started.await()
        job.cancel()
        job.join()
        assertTrue(job.isCancelled)
    }

    @Test fun rejectsOversizedSelectedRegion() = runBlocking {
        val huge = request.copy(region = SignRegion(0.0, 0.0, .9, .9))
        assertEquals(OcrResult.RegionTooLarge, RecognizeKoreanText(KoreanOcrPort { error("must not run") })(huge))
    }
}
