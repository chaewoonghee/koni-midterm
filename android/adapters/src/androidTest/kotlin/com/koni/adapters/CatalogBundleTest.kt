package com.koni.adapters

import androidx.test.platform.app.InstrumentationRegistry
import com.koni.core.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CatalogBundleTest {
    @Test fun packagedCatalogAndImagesAreReadableOffline() = runBlocking {
        val assets = InstrumentationRegistry.getInstrumentation().targetContext.assets
        val catalog = BundledCatalogAdapter(assets, Dispatchers.IO).load()
        assertEquals(100, catalog.signs.size)
        assertEquals(16, catalog.signs.count { it.brand })
        assertEquals(68, catalog.signs.count { it.audioPath != null })
        assertTrue(catalog.comparisons.isNotEmpty())
        assertTrue(catalog.restaurant.getValue("arrival").isNotEmpty())
        assertTrue(catalog.registeredText.isNotEmpty())
        for (sign in catalog.signs) {
            for (language in AppLanguage.entries) {
                assertTrue(sign.localized(language).context.isNotBlank())
                assertTrue(sign.localized(language).tip.isNotBlank())
            }
            assets.open("koni/files/${sign.imagePath}").use { assertTrue(it.read() != -1) }
            sign.audioPath?.let { path -> assets.open("koni/files/$path").use { assertTrue(it.read() != -1) } }
            assertTrue(sign.quiz.contains("[빈칸]"))
            assertTrue(sign.reading.isNotBlank())
        }
    }
}
