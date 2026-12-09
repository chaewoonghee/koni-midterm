package com.koni.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineStudyHtmlTest {
    @Test(expected = IllegalArgumentException::class)
    fun oversizedOfflinePackIsRejectedBeforeAllocatingTheOutputBuffer() {
        val image = "data:image/jpeg;base64," + "A".repeat(300_000)
        val cards = (1..100).map { OfflineStudyCard("s$it", "간판", "sign", "Sign", "", "", "", image,
            "", "", "", true, SignRegion(0.0, 0.0, 1.0, 1.0), "") }
        OfflineStudyHtml.render(OfflineStudyPack("ko", "koni", "All", "2026-10-26", emptyMap(), cards))
    }
    @Test fun largeOfflinePackRendersOneHundredCardsWithinABoundedHeap() {
        val image = "data:image/jpeg;base64," + "A".repeat(160_000)
        val cards = (1..100).map { OfflineStudyCard("s$it", "간판$it", "sign", "Sign", "", "", "", image,
            "", "", "", true, SignRegion(0.0, 0.0, 1.0, 1.0), "") }
        val html = OfflineStudyHtml.render(OfflineStudyPack("ko", "koni", "All", "2026-10-25", emptyMap(), cards))
        assertTrue(html.contains("\"id\":\"s100\""))
        assertTrue(html.length > 16_000_000)
    }
    @Test fun embedsImagesAndReviewActionsInStandaloneHtmlAndEscapesScriptPayload() {
        val card = OfflineStudyCard(
            id = "</script><script>alert(1)</script>", korean = "출구", reading = "chul-gu",
            meaning = "Exit <now>", context = "Go out", tip = "Follow signs", phrase = "출구가 어디예요?",
            imageDataUri = "data:image/jpeg;base64,AA==", credit = "Example", source = "javascript:alert(1)",
            license = "https://example.com/license", generated = false,
            region = SignRegion(.1, .2, .3, .2), comparison = "입구 — Entrance",
        )
        val html = OfflineStudyHtml.render(OfflineStudyPack("en", "koni", "All", "2026-10-22",
            mapOf("brand" to "Offline <study>", "heading" to "Review", "limit" to "No sync"), listOf(card)))
        assertTrue(html.startsWith("<!doctype html>"))
        assertTrue(html.contains("data:image/jpeg;base64,AA=="))
        assertTrue(html.contains("\\u003c/script>"))
        assertTrue(html.contains("data-a=\"known\""))
        assertTrue(html.contains("data-a=\"review\""))
        assertTrue(html.contains("localStorage"))
        assertTrue(html.contains("https://example.com/license"))
        assertFalse(html.contains("javascript:alert"))
        assertFalse(html.contains("https://" + "remote-image.example"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonImageDataUris() {
        val card = OfflineStudyCard("id", "한글", "han-geul", "Korean", "context", "tip", "", "javascript:alert(1)", "", "", "", true, SignRegion(0.0, 0.0, 1.0, 1.0), "")
        OfflineStudyHtml.render(OfflineStudyPack("ko", "koni", "전체", "2026-10-22", emptyMap(), listOf(card)))
    }
}
