package com.koni.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class TranslateConfirmedTextTest {
    @Test fun verifiedRestaurantNameIsNotSentAsOrdinaryWordsToMachineTranslation() = runBlocking {
        var calls = 0
        val useCase = TranslateConfirmedText(TranslationPort { calls++; "Recognized noodles" })
        val expected = listOf("Injeong Guksu (Korean noodle shop)", "Injeong Guksu (Korean noodle shop)",
            "インジョングクス（韓国の麺料理店）", "Injeong Guksu（韩国面馆）", "Injeong Guksu（韓國麵店）", "Quán mì Hàn Quốc Injeong Guksu")
        AppLanguage.entries.forEach { language ->
            assertEquals(TranslationResult.Success(expected[language.ordinal]), useCase("인정국 수", language))
        }
        assertEquals(0, calls)
    }
    @Test fun `rejects blank and UTF8 above 500 bytes before network call`() = runBlocking {
        var calls = 0
        val useCase = TranslateConfirmedText(TranslationPort { calls++; "translated" })
        assertEquals(TranslationResult.Empty, useCase("  \n", AppLanguage.EN))
        assertEquals(TranslationResult.TooLong, useCase("가".repeat(167), AppLanguage.EN)) // 501 UTF-8 bytes
        assertEquals(0, calls)
    }

    @Test fun `accepts exactly 500 UTF8 bytes and sends trimmed confirmed text`() = runBlocking {
        var received: TranslationRequest? = null
        val useCase = TranslateConfirmedText(TranslationPort { received = it; "  English  " })
        assertEquals(TranslationResult.Success("English"), useCase("  " + "a".repeat(500) + "  ", AppLanguage.EN))
        assertEquals("a".repeat(500), received?.confirmedText)
    }

    @Test fun `cache keys include target language`() = runBlocking {
        val targets = mutableListOf<AppLanguage>()
        val useCase = TranslateConfirmedText(TranslationPort { targets += it.target; "meaning-${it.target.code}" })
        assertEquals(TranslationResult.Success("meaning-en"), useCase("약국", AppLanguage.EN))
        assertEquals(TranslationResult.Success("meaning-en", cached = true), useCase("약국", AppLanguage.EN))
        assertEquals(TranslationResult.Success("meaning-ja"), useCase("약국", AppLanguage.JA))
        assertEquals(listOf(AppLanguage.EN, AppLanguage.JA), targets)
    }

    @Test fun `distinguishes timeout empty response and backend failure`() = runBlocking {
        val timeout = TranslateConfirmedText(TranslationPort { delay(100); "late" }, timeoutMillis = 10)
        assertEquals(TranslationResult.TimedOut, timeout("hello", AppLanguage.EN))
        assertEquals(TranslationResult.Failed, TranslateConfirmedText(TranslationPort { " " })("hello", AppLanguage.EN))
        assertEquals(TranslationResult.Failed, TranslateConfirmedText(TranslationPort { error("offline") })("hello", AppLanguage.EN))
    }

    @Test fun `caller cancellation is propagated`() = runBlocking {
        val waiting = CompletableDeferred<String?>()
        val useCase = TranslateConfirmedText(TranslationPort { waiting.await() })
        val job = launch { useCase("hello", AppLanguage.EN) }
        yield()
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
    }

    @Test fun `registered text comparison ignores spacing and punctuation with english fallback`() {
        val fixture = fixtureCatalog()
        val first = fixture.signs.first()
        val record = RegisteredSignText(first.imagePath, "성신여대입구", "", SignRegion(0.1, 0.2, 0.3, 0.1), "test")
        val catalog = fixture.copy(registeredText = listOf(record))
        val found = LookupRegisteredSignText()("성신여대 입구!", catalog, AppLanguage.VI) as RegisteredTextLookupResult.Match
        assertEquals("성신여대입구", found.displayText)
        assertEquals("성신여대입구", (LookupRegisteredSignText()("성신여대입구", catalog, AppLanguage.KO) as RegisteredTextLookupResult.Match).displayText)
        assertEquals(RegisteredTextLookupResult.NoMatch, LookupRegisteredSignText()("다른 표지", catalog, AppLanguage.EN))
    }

    @Test fun `all bundled learning signs are searchable even without a per-photo OCR record`() {
        val catalog = fixtureCatalog().copy(registeredText = emptyList())
        val sign = catalog.signs.last()
        val found = LookupRegisteredSignText()(sign.ko, catalog, AppLanguage.EN) as RegisteredTextLookupResult.Match
        assertEquals(sign.id, found.text.signId)
        assertEquals(sign.localized(AppLanguage.EN).meaning, found.displayText)
        val japanese = LookupRegisteredSignText()(sign.ko, catalog, AppLanguage.JA) as RegisteredTextLookupResult.Match
        assertEquals(sign.localized(AppLanguage.JA).meaning, japanese.displayText)
    }
}
