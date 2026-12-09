package com.koni.adapters

import android.content.ContentValues
import android.provider.MediaStore
import android.provider.MediaStore.Downloads
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidOfflineDocumentAdapterTest {
    @Test fun writesAndClosesUtf8DocumentBeforeReportingSuccess() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val values = ContentValues().apply {
            put(Downloads.DISPLAY_NAME, "koni-offline-adapter-test.html")
            put(Downloads.MIME_TYPE, "text/html")
            put(Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
            put(Downloads.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(Downloads.EXTERNAL_CONTENT_URI, values) ?: error("MediaStore insert failed")
        val executor = Executors.newSingleThreadExecutor()
        try {
            val adapter = AndroidOfflineDocumentAdapter(context, executor.asCoroutineDispatcher())
            val html = "<!doctype html><meta charset=utf-8><p>안녕 · 你好 · Xin chào</p>"
            assertEquals(com.koni.core.OfflineWriteResult.Saved, adapter.write(uri.toString(), html))
            context.contentResolver.update(uri, ContentValues().apply { put(Downloads.IS_PENDING, 0) }, null, null)
            val loaded = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            assertEquals(html, loaded)
        } finally {
            context.contentResolver.delete(uri, null, null)
            executor.shutdownNow()
        }
    }

    @Test fun invalidDocumentUriIsNeverReportedAsSaved() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val adapter = AndroidOfflineDocumentAdapter(context, kotlinx.coroutines.Dispatchers.IO)
        assertTrue(adapter.write("content://missing.provider/no-document", "<p>test</p>") is com.koni.core.OfflineWriteResult.Failed)
    }
}
