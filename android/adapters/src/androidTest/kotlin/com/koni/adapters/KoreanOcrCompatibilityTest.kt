package com.koni.adapters

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import androidx.test.platform.app.InstrumentationRegistry
import com.koni.core.ImageRef
import com.koni.core.OcrRequest
import com.koni.core.PhotoAdjustment
import com.koni.core.PhotoId
import com.koni.core.SignRegion
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 1 compatibility probe only, not a claim about natural sign OCR accuracy. */
class KoreanOcrCompatibilityTest {
    @Test fun bundledKoreanModelRecognizesAControlledGreeting() {
        val image = Bitmap.createBitmap(800, 400, Bitmap.Config.ARGB_8888)
        val recognizer = TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        try {
            Canvas(image).apply {
                drawColor(Color.WHITE)
                drawText("안녕", 80f, 240f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 160f
                })
            }
            val result = Tasks.await(recognizer.process(InputImage.fromBitmap(image, 0)), 45, TimeUnit.SECONDS)
            assertTrue("Korean model result: ${result.text}", result.text.replace(" ", "").contains("안녕"))
        } finally {
            recognizer.close()
            image.recycle()
        }
    }

    @Test fun productionAdapterReturnsLineBoxesMappedToOriginalPhoto() = runBlocking {
        val image = Bitmap.createBitmap(900, 500, Bitmap.Config.ARGB_8888)
        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "phase11-ocr-${System.nanoTime()}.png")
        try {
            Canvas(image).apply {
                drawColor(Color.WHITE)
                drawText("안녕", 260f, 310f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 160f })
            }
            file.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            val selected = SignRegion(.2, .2, .6, .6)
            val rows = AndroidKoreanOcr().recognize(OcrRequest(PhotoId("phase11"), ImageRef(file.absolutePath), 900, 500, selected))
            assertTrue("Adapter candidates: $rows", rows.any { it.text.replace(" ", "").contains("안녕") })
            rows.forEach { row ->
                assertTrue(row.region.x >= selected.x && row.region.y >= selected.y)
                assertTrue(row.region.x + row.region.width <= selected.x + selected.width + .01)
                assertTrue(row.region.y + row.region.height <= selected.y + selected.height + .01)
            }
        } finally {
            image.recycle()
            file.delete()
        }
    }

    @Test fun productionAdapterReadsLongKoreanPlaceNameAndSeparatesBlankPhoto() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "phase11-place-${System.nanoTime()}.png")
        val bitmap = Bitmap.createBitmap(1600, 500, Bitmap.Config.ARGB_8888)
        try {
            Canvas(bitmap).apply {
                drawColor(Color.WHITE)
                drawText("성신여대입구", 70f, 330f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 180f })
            }
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            val recognizer = AndroidKoreanOcr()
            val request = OcrRequest(PhotoId("phase11-place"), ImageRef(file.absolutePath), 1600, 500)
            val found = recognizer.recognize(request).joinToString("") { it.text }.replace(" ", "")
            assertTrue("Controlled place-name result: $found", found.contains("성신여대입구"))

            Canvas(bitmap).drawColor(Color.WHITE)
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            assertTrue(AndroidKoreanOcr().recognize(request).isEmpty())
        } finally {
            bitmap.recycle()
            file.delete()
        }
    }

    @Test fun productionAdapterCanRepeatRecognitionWithoutRetainingSourceBitmaps() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.cacheDir, "phase22-ocr-stress-${System.nanoTime()}.png")
        val bitmap = Bitmap.createBitmap(1200, 420, Bitmap.Config.ARGB_8888)
        try {
            Canvas(bitmap).apply {
                drawColor(Color.WHITE)
                drawText("약국", 180f, 290f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 190f })
            }
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            val request = OcrRequest(PhotoId("phase22-repeat"), ImageRef(file.absolutePath), 1200, 420)
            val adapter = AndroidKoreanOcr()
            repeat(2) { assertTrue(adapter.recognize(request).any { it.text.contains("약국") }) } // warm up model/runtime
            Runtime.getRuntime().gc()
            val before = DebugMemory.pssKb(context)
            repeat(8) { index ->
                val result = adapter.recognize(request)
                assertTrue("Recognition failed on repetition $index: $result", result.any { it.text.contains("약국") })
            }
            Runtime.getRuntime().gc()
            val after = DebugMemory.pssKb(context)
            Log.i("Phase22Ocr", "warm PSS before=${before}KB after=${after}KB delta=${after - before}KB, repetitions=8")
            // A generous guard catches retained photo/bitmap growth while tolerating ML Kit caches.
            assertTrue("Repeated OCR retained excessive process memory: before=${before}KB after=${after}KB", after - before < 64 * 1024)
        } finally {
            bitmap.recycle()
            file.delete()
        }
    }
}

private object DebugMemory {
    fun pssKb(context: android.content.Context): Int {
        val manager = context.getSystemService(android.app.ActivityManager::class.java)
        val pid = android.os.Process.myPid()
        return manager.getProcessMemoryInfo(intArrayOf(pid)).firstOrNull()?.totalPss ?: 0
    }
}
