package com.koni.app.ui

import com.koni.core.*
import org.junit.Assert.*
import org.junit.Test

class UiContentTest {
    private val sign = Sign("example", "약국", "places", false, "yak-guk", "example.jpg", true,
        mapOf(AppLanguage.EN to SignTranslation("Pharmacy", "", "")), photoPrompt = "INTERNAL image generation instructions")

    @Test fun publicPhotoCreditsDoNotExposeInternalGenerationInstructionsInAnyLocale() {
        AppLanguage.entries.forEach { language ->
            val disclosure = generatedPhotoDescription(sign, language)
            assertFalse(disclosure.contains("INTERNAL"))
            assertFalse(disclosure.contains(sign.photoPrompt))
            assertTrue(disclosure.isNotBlank())
        }
    }

    @Test fun savedChineseReviewUsesReviewEditingTitleInsteadOfStudyReview() {
        val signs = (1..7).map { sign.copy(id = "s$it") }
        val catalog = SignCatalog(signs, signs.map { it.id }, mapOf(AppLanguage.ZH_CN to mapOf(
            "last_review" to "再次复习", "save_my_review" to "保存我的评价",
            "review_title_edit" to "修改我的评价", "review_title_write" to "写下我的评价")))
        assertEquals("修改我的评价", journalReviewHeading(catalog, AppLanguage.ZH_CN, true))
        assertEquals("写下我的评价", journalReviewHeading(catalog, AppLanguage.ZH_CN, false))
    }
}
