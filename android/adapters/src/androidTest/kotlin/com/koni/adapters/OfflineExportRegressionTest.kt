package com.koni.adapters

import android.graphics.BitmapFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.koni.core.*
import java.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OfflineExportRegressionTest {
    @Test fun allOneHundredBundledSignsProduceABoundedStandaloneHtmlFile() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val catalog = BundledCatalogAdapter(context.assets, Dispatchers.IO).load()
        val images = AndroidOfflineImages(BundledImageAdapter(context.assets, Dispatchers.IO), Dispatchers.IO)
        val sample = images.read(catalog.signs.first().imagePath)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(sample, 0, sample.size, bounds)
        assertTrue(bounds.outWidth <= AndroidOfflineImages.MAX_EDGE && bounds.outHeight <= AndroidOfflineImages.MAX_EDGE)
        val result = BuildOfflineStudyHtml(images, Clock.systemUTC())(catalog, AppLanguage.KO,
            LearningSnapshot(), OfflineStudyScope.ALL) as OfflinePackResult.Ready
        assertEquals(100, result.cardCount)
        assertTrue("Offline export exceeded 25 MiB: ${result.byteCount}", result.byteCount < 25 * 1024 * 1024)
        assertTrue(result.html.contains("data:image/jpeg;base64,"))
        val output = java.io.File(context.cacheDir, "qa-offline-export.html")
        try {
            output.writer(Charsets.UTF_8).use { it.write(result.html) }
            assertEquals(result.byteCount.toLong(), output.length())
        } finally { output.delete() }
    }
}
