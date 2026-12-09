package com.koni.adapters

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.koni.core.AppLanguage
import com.koni.core.TranslationRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MyMemoryTranslationTest {
    @Test fun sendsOnlyEncodedConfirmedTextAndParsesSuccessfulResponse() = runBlocking {
        var called = ""
        val adapter = MyMemoryTranslationAdapter(Dispatchers.IO, request = { url ->
            called = url
            200 to """{"responseStatus":200,"responseData":{"translatedText":"Pharmacy"}}"""
        })
        assertEquals("Pharmacy", adapter.translate(TranslationRequest("약국 & 카페", AppLanguage.EN)))
        val uri = Uri.parse(called)
        assertEquals("약국 & 카페", uri.getQueryParameter("q"))
        assertEquals("ko|en", uri.getQueryParameter("langpair"))
        assertEquals(setOf("q", "langpair"), uri.queryParameterNames)
        assertFalse(called.contains("photo"))
    }

    @Test fun mapsSelectedLanguageAndRejectsRateLimitServerMalformedAndEmptyResponses() = runBlocking {
        var url = ""
        fun adapter(status: Int, body: String) = MyMemoryTranslationAdapter(Dispatchers.IO, request = { url = it; status to body })
        assertEquals("药店", adapter(200, """{"responseStatus":200,"responseData":{"translatedText":"药店"}}""")
            .translate(TranslationRequest("약국", AppLanguage.ZH_CN)))
        assertEquals("ko|zh-CN", Uri.parse(url).getQueryParameter("langpair"))
        assertNull(adapter(429, "too many").translate(TranslationRequest("약국", AppLanguage.EN)))
        assertNull(adapter(503, "busy").translate(TranslationRequest("약국", AppLanguage.EN)))
        assertNull(adapter(200, "{").translate(TranslationRequest("약국", AppLanguage.EN)))
        assertNull(adapter(200, """{"responseStatus":200,"responseData":{"translatedText":" "}}""")
            .translate(TranslationRequest("약국", AppLanguage.EN)))
    }
}
