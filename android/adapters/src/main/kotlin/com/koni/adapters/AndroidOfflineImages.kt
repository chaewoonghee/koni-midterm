package com.koni.adapters

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import com.koni.core.BundledImagePort
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/** Offline files need display-sized photos, not the original multi-megabyte assets. */
class AndroidOfflineImages(private val source: BundledImagePort, private val io: CoroutineDispatcher) : BundledImagePort {
    override suspend fun read(path: String): ByteArray = withContext(io) {
        val bytes = source.read(path)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_EDGE) sample *= 2
        val decoded = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }))
        val scale = (MAX_EDGE.toDouble() / max(decoded.width, decoded.height)).coerceAtMost(1.0)
        val output = Bitmap.createBitmap((decoded.width * scale).roundToInt().coerceAtLeast(1),
            (decoded.height * scale).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        try {
            Canvas(output).apply {
                drawColor(Color.WHITE)
                drawBitmap(decoded, null, android.graphics.Rect(0, 0, output.width, output.height),
                    android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
            }
            ByteArrayOutputStream().use { stream ->
                check(output.compress(Bitmap.CompressFormat.JPEG, 72, stream))
                stream.toByteArray()
            }
        } finally { output.recycle(); decoded.recycle() }
    }

    companion object { const val MAX_EDGE = 640 }
}
