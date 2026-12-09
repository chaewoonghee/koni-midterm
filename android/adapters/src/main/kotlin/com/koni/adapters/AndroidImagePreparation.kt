package com.koni.adapters

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import com.koni.core.ImagePreparationPort
import com.koni.core.ImageRef
import com.koni.core.PhotoId
import com.koni.core.PreparedPhoto
import com.koni.core.PhotoSourceMetadata
import com.koni.core.PreparePhotoInput
import java.io.File
import java.io.FileOutputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Copies picked/captured content to a bounded, app-private cache and normalizes EXIF orientation. */
class AndroidImagePreparation(context: Context, private val io: CoroutineDispatcher) : ImagePreparationPort {
    private val app = context.applicationContext
    private val resolver = app.contentResolver
    private val directory = File(app.cacheDir, "photo-inputs")

    init { runCatching { directory.mkdirs(); directory.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > MAX_CACHE_AGE_MS }?.forEach(File::delete) } }

    override suspend fun inspect(source: String): PhotoSourceMetadata? = withContext(io) {
        val uri = sourceUri(source) ?: return@withContext null
        try {
            val type = sniff(uri) ?: return@withContext null
            if (type !in PreparePhotoInput.ACCEPTED_MIME_TYPES) return@withContext PhotoSourceMetadata(type, 1, 1, 1)
            val size = resolver.openFileDescriptor(uri, "r")?.use { it.statSize }?.takeIf { it > 0 }
                ?: countAtMost(uri, PreparePhotoInput.MAX_BYTES + 1)
            if (size <= 0 || size > PreparePhotoInput.MAX_BYTES) return@withContext PhotoSourceMetadata(type, size, 1, 1)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = resolver.openInputStream(uri) ?: return@withContext null
            boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
            // Some supported OEM decoders leave outMimeType empty even for a valid JPEG.
            // The independently sniffed file signature identifies the actual container;
            // positive bounds plus a full sampled decode are still required below.
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null
            val orientation = runCatching {
                resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
            }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
            val swapsAxes = orientation in setOf(ExifInterface.ORIENTATION_TRANSPOSE, ExifInterface.ORIENTATION_ROTATE_90,
                ExifInterface.ORIENTATION_TRANSVERSE, ExifInterface.ORIENTATION_ROTATE_270)
            PhotoSourceMetadata(type, size, if (swapsAxes) bounds.outHeight else bounds.outWidth,
                if (swapsAxes) bounds.outWidth else bounds.outHeight)
        } catch (_: Exception) { null }
    }

    override suspend fun prepare(source: String, id: PhotoId): ImageRef? = withContext(io) {
        val info = inspect(source) ?: return@withContext null
        if (info.bytes > PreparePhotoInput.MAX_BYTES || info.width.toLong() * info.height.toLong() > PreparePhotoInput.MAX_PIXELS) return@withContext null
        val uri = sourceUri(source) ?: return@withContext null
        var bitmap: Bitmap? = null
        var oriented: Bitmap? = null
        var flattened: Bitmap? = null
        var output: File? = null
        try {
            val sample = sampleSize(info.width, info.height)
            val options = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 }
            bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return@withContext null
            if (bitmap!!.width <= 0 || bitmap!!.height <= 0 || bitmap!!.width.toLong() * bitmap!!.height > MAX_DECODE_PIXELS) return@withContext null
            val orientation = resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                ?: ExifInterface.ORIENTATION_NORMAL
            val matrix = orientationMatrix(orientation)
            oriented = if (matrix.isIdentity) bitmap else Bitmap.createBitmap(bitmap!!, 0, 0, bitmap!!.width, bitmap!!.height, matrix, true)
            val encoded = if (oriented!!.hasAlpha()) {
                Bitmap.createBitmap(oriented!!.width, oriented!!.height, Bitmap.Config.ARGB_8888).also { opaque ->
                    Canvas(opaque).apply { drawColor(Color.WHITE); drawBitmap(oriented!!, 0f, 0f, null) }
                    flattened = opaque
                }
            } else oriented!!
            output = safeFile("prepared-${id.value}.jpg")
            if (!output!!.parentFile!!.exists() && !output!!.parentFile!!.mkdirs()) return@withContext null
            FileOutputStream(output!!).use { stream -> check(encoded.compress(Bitmap.CompressFormat.JPEG, 91, stream)) }
            if (output!!.length() <= 0) return@withContext null
            ImageRef(output!!.canonicalPath)
        } catch (_: Exception) {
            output?.delete(); null
        } finally {
            if (oriented !== bitmap) oriented?.recycle()
            flattened?.recycle()
            bitmap?.recycle()
        }
    }

    override suspend fun prepareBundled(path: String, id: PhotoId) = withContext(io) {
        if (path.isBlank() || path.length > 240 || path.startsWith('/') || path.contains("..")) return@withContext null
        val mime = when (path.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> return@withContext null
        }
        val bytes = try {
            app.assets.open("koni/files/$path").use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > PreparePhotoInput.MAX_BYTES) return@withContext null
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
        } catch (_: Exception) { return@withContext null }
        if (bytes.isEmpty()) return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth.toLong() * bounds.outHeight > PreparePhotoInput.MAX_PIXELS) return@withContext null
        val output = try { safeFile("prepared-${id.value}.jpg") } catch (_: Exception) { return@withContext null }
        try {
            FileOutputStream(output).use { it.write(bytes); it.fd.sync() }
            PreparedPhoto(id, ImageRef(output.canonicalPath), mime, bytes.size.toLong(), bounds.outWidth, bounds.outHeight)
        } catch (_: Exception) { output.delete(); null }
    }

    override fun exists(image: ImageRef): Boolean = runCatching {
        val file = File(image.value).canonicalFile
        val allowed = file.parentFile == directory.canonicalFile || file.parentFile == File(app.filesDir, "photo-library").canonicalFile
        allowed && file.isFile && file.length() > 0
    }.getOrDefault(false)
    override fun delete(image: ImageRef) { runCatching { safeFileForPath(image.value).delete() } }

    override fun createCameraOutput(id: PhotoId): String? = runCatching {
        if (!directory.exists() && !directory.mkdirs()) return null
        val file = safeFile("camera-${id.value}.jpg")
        if (!file.createNewFile()) return null
        FileProvider.getUriForFile(app, "${app.packageName}.files", file).toString()
    }.getOrNull()

    override fun discardCameraOutput(source: String) {
        val uri = sourceUri(source) ?: return
        val name = uri.lastPathSegment ?: return
        if (name.matches(Regex("camera-[a-zA-Z0-9-]{1,80}\\.jpg"))) runCatching { safeFile(name).delete() }
    }

    private fun sourceUri(raw: String): Uri? = runCatching {
        val uri = Uri.parse(raw)
        if (uri.scheme == "content" || (uri.scheme == "file" && uri.path?.startsWith(app.cacheDir.canonicalPath) == true)) uri else null
    }.getOrNull()

    private fun sniff(uri: Uri): String? {
        val signature = resolver.openInputStream(uri)?.use { input -> ByteArray(12).also { buffer ->
            var offset = 0
            while (offset < buffer.size) { val read = input.read(buffer, offset, buffer.size - offset); if (read < 0) break; offset += read }
        } } ?: return null
        return when {
            signature.size >= 3 && signature[0] == 0xFF.toByte() && signature[1] == 0xD8.toByte() && signature[2] == 0xFF.toByte() -> "image/jpeg"
            signature.size >= 8 && signature.take(8).map { it.toInt() and 0xFF } == listOf(137, 80, 78, 71, 13, 10, 26, 10) -> "image/png"
            signature.size >= 12 && String(signature, 0, 4, Charsets.US_ASCII) == "RIFF" && String(signature, 8, 4, Charsets.US_ASCII) == "WEBP" -> "image/webp"
            else -> "application/octet-stream"
        }
    }

    private fun countAtMost(uri: Uri, limit: Long): Long = resolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArray(8192); var total = 0L
        while (total < limit) { val read = input.read(buffer, 0, minOf(buffer.size.toLong(), limit - total).toInt()); if (read < 0) break; total += read }
        total
    } ?: 0L

    private fun sampleSize(width: Int, height: Int): Int {
        var sample = 1
        while (width.toLong() / sample * (height.toLong() / sample) > MAX_DECODE_PIXELS || maxOf(width, height) / sample > MAX_EDGE) sample *= 2
        return sample
    }

    private fun orientationMatrix(orientation: Int) = Matrix().apply {
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { setRotate(90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { setRotate(-90f); postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> setRotate(-90f)
        }
    }

    private fun safeFile(name: String): File {
        require(name.matches(Regex("(?:camera|prepared)-[a-zA-Z0-9-]{1,80}\\.jpg")))
        val file = File(directory, name).canonicalFile
        require(file.parentFile == directory.canonicalFile)
        return file
    }
    private fun safeFileForPath(path: String): File {
        val file = File(path).canonicalFile
        require(file.parentFile == directory.canonicalFile && file.name.startsWith("prepared-"))
        return file
    }

    companion object {
        private const val MAX_DECODE_PIXELS = 4_000_000L
        private const val MAX_EDGE = 2560
        private const val MAX_CACHE_AGE_MS = 48 * 60 * 60 * 1000L
    }
}
