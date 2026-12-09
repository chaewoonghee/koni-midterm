package com.koni.core

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCatalogTest {
    @Test fun `language selection honors saved and device locales with English fallback`() {
        assertEquals(AppLanguage.ZH_TW, AppLanguage.initial(null, listOf("zh-Hant-HK")))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.initial(null, listOf("zh-SG")))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.initial(null, listOf("zh-Hans-TW")))
        assertEquals(AppLanguage.ZH_TW, AppLanguage.initial(null, listOf("zh-Hant-CN")))
        assertEquals(AppLanguage.JA, AppLanguage.initial(null, listOf("fr-FR", "ja-JP")))
        assertEquals(AppLanguage.EN, AppLanguage.initial(null, listOf("fr-FR")))
        assertEquals(AppLanguage.VI, AppLanguage.initial("vi", listOf("ko-KR")))
        assertEquals(AppLanguage.KO, AppLanguage.initial("invalid", listOf("ko-KR")))
    }

    @Test fun `featured sign changes only at Korean midnight and cycles seven days`() {
        val catalog = catalog()
        fun today(at: String) = catalog.today(Clock.fixed(Instant.parse(at), ZoneOffset.ofHours(-8))).id
        assertEquals("s0", today("2026-10-14T00:00:00Z"))
        assertEquals("s0", today("2026-10-14T14:59:59Z"))
        assertEquals("s1", today("2026-10-14T15:00:00Z"))
        assertEquals("s0", today("2026-10-21T00:00:00Z"))
        assertEquals("s6", today("2026-10-13T00:00:00Z"))
    }

    @Test fun `pharmacy is featured only on the requested Korean date`() {
        val base = catalog()
        val catalog = base.copy(signs = base.signs + base.signs.first().copy(id = "pharmacy-word"))
        fun today(at: String) = catalog.today(Clock.fixed(Instant.parse(at), ZoneOffset.UTC)).id
        assertEquals("s5", today("2026-10-26T14:59:59Z"))
        assertEquals("pharmacy-word", today("2026-10-26T15:00:00Z"))
        assertEquals("pharmacy-word", today("2026-10-27T14:59:59Z"))
        assertEquals("s0", today("2026-10-27T15:00:00Z"))
    }

    @Test fun `scope counts use catalog size including new fixtures and brand collection`() {
        val catalog = catalog(101)
        assertEquals(101, catalog.select(SignScope.ALL).size)
        assertEquals(16, catalog.select(SignScope.BRANDS).size)
        assertEquals(101, SignScope.categories.sumOf { catalog.select(it).size })
        assertTrue(catalog.select(SignScope.FOOD).all { it.category == "food" })
    }

    @Test fun `changing display language keeps Korean originals and falls back to English`() {
        val sign = catalog().signs.first()
        assertEquals("간판0", sign.ko)
        assertEquals("English", sign.localized(AppLanguage.JA).meaning)
        assertEquals("간판0", sign.ko)
    }

    @Test fun `catalog rejects duplicate ids and invalid daily references`() {
        val valid = catalog()
        assertTrue(runCatching { valid.copy(signs = valid.signs + valid.signs.first()) }.isFailure)
        assertTrue(runCatching { valid.copy(dailyIds = listOf("unknown")) }.isFailure)
        assertFalse(valid.signs.isEmpty())
    }

    private fun catalog(count: Int = 100): SignCatalog = SignCatalog(
        signs = List(count) { i -> Sign(
            id = "s$i", ko = "간판$i", category = SignScope.categories[i % 5].category!!,
            brand = i < 16, reading = "gan-pan", imagePath = "test.jpg", generated = true,
            translations = mapOf(AppLanguage.EN to SignTranslation("English", "Context", "Tip")),
        ) },
        dailyIds = List(7) { "s$it" },
        labels = emptyMap(),
    )
}
