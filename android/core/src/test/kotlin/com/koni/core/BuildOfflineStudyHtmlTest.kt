package com.koni.core

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildOfflineStudyHtmlTest {
    @Test fun reencodedJpegUsesJpegMimeEvenWhenOriginalAssetWasPng() = runBlocking {
        val converted = BuildOfflineStudyHtml(BundledImagePort { byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte()) }, Clock.systemUTC())
        val pngCatalog = catalog.copy(signs = signs.map { it.copy(imagePath = it.id + ".png") })
        val result = converted(pngCatalog, AppLanguage.EN, LearningSnapshot(), OfflineStudyScope.ALL) as OfflinePackResult.Ready
        assertTrue(result.html.contains("data:image/jpeg;base64,"))
        assertTrue(!result.html.contains("data:image/png;base64,"))
    }
    private val signs = listOf("food", "shops", "transport", "places", "notices", "food", "shops").mapIndexed { i, category ->
        Sign("s$i", "단어$i", category, false, "dan-eo", "s$i.jpg", false,
            mapOf(AppLanguage.EN to SignTranslation("meaning $i", "context $i", "tip $i")), phrase = "phrase $i")
    }
    private val catalog = SignCatalog(signs, signs.take(7).map { it.id }, mapOf(AppLanguage.EN to mapOf(
        "food" to "Food", "all_signs" to "All signs", "look_sign" to "Read the sign",
        "read_as" to "Reading", "english_meaning" to "Meaning", "travel_tip" to "Tip",
        "tip_phrase" to "Say", "compare" to "Compare", "review_again" to "Review again",
        "know_it" to "I know it", "offline_review" to "Review again", "offline_swipe_hint" to "Swipe",
        "offline_complete" to "Complete", "offline_restart" to "Restart", "offline_undo" to "Undo",
        "offline_step3" to "Check offline", "offline_limit" to "Not synced", "offline_brand_title" to "koni",
        "photo_credits" to "Photo credit", "shops" to "Shops", "transport" to "Transport", "places" to "Places", "notices" to "Notices",
    )))
    private val builder = BuildOfflineStudyHtml(BundledImagePort { byteArrayOf(1, 2, 3) }, Clock.fixed(Instant.parse("2026-10-22T10:00:00Z"), ZoneOffset.UTC))

    @Test fun categoryAndLastReviewFiltersGenerateOnlyTheirSelectedCards() = runBlocking {
        val learning = LearningSnapshot(progress = mapOf("s1" to ReviewProgress(0, Instant.parse("2026-10-22T00:00:00Z"), Rating.REVIEW_AGAIN, 1)))
        val food = builder(catalog, AppLanguage.EN, learning, OfflineStudyScope.FOOD) as OfflinePackResult.Ready
        val review = builder(catalog, AppLanguage.EN, learning, OfflineStudyScope.LAST_REVIEW) as OfflinePackResult.Ready
        assertEquals(2, food.cardCount)
        assertTrue(food.html.contains("meaning 0"))
        assertEquals(1, review.cardCount)
        assertTrue(review.html.contains("meaning 1"))
        assertTrue(review.html.contains("data:image/jpeg;base64,AQID"))
        assertEquals(review.html.toByteArray(Charsets.UTF_8).size, review.byteCount)
    }

    @Test fun emptyReviewFilterDoesNotCreateAMisleadingEmptyFile() = runBlocking {
        assertEquals(OfflinePackResult.Empty, builder(catalog, AppLanguage.EN, LearningSnapshot(), OfflineStudyScope.LAST_REVIEW))
    }
}
