package com.koni.adapters

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.koni.core.KoreanOcrPort
import com.koni.core.OcrCandidate
import com.koni.core.OcrRequest
import com.koni.core.PhotoPoint
import com.koni.core.PhotoRect
import com.koni.core.SignRegion
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** On-device Korean OCR. Source image and pixels remain in app-private storage. */
class AndroidKoreanOcr : KoreanOcrPort {
    override suspend fun recognize(request: OcrRequest): List<OcrCandidate> = withContext(Dispatchers.IO) {
        val decoded = BitmapFactory.decodeFile(request.image.value) ?: throw IllegalArgumentException("Unreadable image")
        var input: Bitmap? = null
        var processing: Task<com.google.mlkit.vision.text.Text>? = null
        val recognizer = TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
        val released = AtomicBoolean(false)
        val release = {
            if (released.compareAndSet(false, true)) {
                recognizer.close()
                input?.takeIf { it !== decoded }?.recycle()
                if (!decoded.isRecycled) decoded.recycle()
            }
        }
        try {
            input = prepare(decoded, request)
            val prepared = input
            val task = recognizer.process(InputImage.fromBitmap(prepared, 0))
            processing = task
            val result = await(task)
            result.textBlocks.flatMap { block -> block.lines.mapNotNull { line ->
                val bounds = line.boundingBox ?: return@mapNotNull null
                val local = PhotoRect(
                    (bounds.left.toDouble() / prepared.width).coerceIn(0.0, 1.0),
                    (bounds.top.toDouble() / prepared.height).coerceIn(0.0, 1.0),
                    (bounds.right.toDouble() / prepared.width).coerceIn(0.0, 1.0),
                    (bounds.bottom.toDouble() / prepared.height).coerceIn(0.0, 1.0),
                )
                OcrCandidate(line.text, mapToPhoto(local, request), line.confidence.takeIf { it >= 0f })
            } }
        } catch (cancelled: CancellationException) {
            val activeTask = processing
            if (activeTask != null && !activeTask.isComplete) activeTask.addOnCompleteListener { release() }
            else release()
            throw cancelled
        } finally {
            if (processing?.isComplete != false) release()
        }
    }

    private fun prepare(source: Bitmap, request: OcrRequest): Bitmap {
        val selected = request.region ?: SignRegion(0.0, 0.0, 1.0, 1.0)
        val left = (selected.x * source.width).toInt().coerceIn(0, source.width - 1)
        val top = (selected.y * source.height).toInt().coerceIn(0, source.height - 1)
        val right = ((selected.x + selected.width) * source.width).toInt().coerceIn(left + 1, source.width)
        val bottom = ((selected.y + selected.height) * source.height).toInt().coerceIn(top + 1, source.height)
        var result = Bitmap.createBitmap(source, left, top, right - left, bottom - top)
        if (request.adjustment.rotationDegrees != 0) {
            val rotated = Bitmap.createBitmap(result, 0, 0, result.width, result.height, Matrix().apply { postRotate(request.adjustment.rotationDegrees.toFloat()) }, true)
            if (rotated !== result) result.recycle()
            result = rotated
        }
        if (request.adjustment.brightness != 0f || request.adjustment.contrast != 1f) {
            val filtered = Bitmap.createBitmap(result.width, result.height, Bitmap.Config.ARGB_8888)
            val values = floatArrayOf(
                request.adjustment.contrast, 0f, 0f, 0f, request.adjustment.brightness * 255f,
                0f, request.adjustment.contrast, 0f, 0f, request.adjustment.brightness * 255f,
                0f, 0f, request.adjustment.contrast, 0f, request.adjustment.brightness * 255f,
                0f, 0f, 0f, 1f, 0f,
            )
            Canvas(filtered).drawBitmap(result, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix(values)) })
            result.recycle()
            result = filtered
        }
        return result
    }

    private fun mapToPhoto(box: PhotoRect, request: OcrRequest): SignRegion {
        val selected = request.region ?: SignRegion(0.0, 0.0, 1.0, 1.0)
        val points = listOf(PhotoPoint(box.left, box.top), PhotoPoint(box.right, box.top), PhotoPoint(box.left, box.bottom), PhotoPoint(box.right, box.bottom)).map { p ->
            val (x, y) = when (request.adjustment.rotationDegrees) {
                90 -> p.y to (1 - p.x)
                180 -> (1 - p.x) to (1 - p.y)
                270 -> (1 - p.y) to p.x
                else -> p.x to p.y
            }
            PhotoPoint(selected.x + x * selected.width, selected.y + y * selected.height)
        }
        return SignRegion(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x } - points.minOf { it.x }, points.maxOf { it.y } - points.minOf { it.y })
    }

    private suspend fun <T> await(task: Task<T>): T = suspendCancellableCoroutine { continuation ->
        task.addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
            .addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
            .addOnCanceledListener { if (continuation.isActive) continuation.cancel(CancellationException("OCR cancelled")) }
    }
}
