package com.koni.core

import kotlinx.coroutines.CancellationException

@JvmInline
value class PhotoId(val value: String) {
    init { require(value.matches(Regex("[A-Za-z0-9-]{1,80}"))) }
}

/** App-private, temporary image created only after content and resource limits are validated. */
data class ImageRef(val value: String) {
    init { require(value.isNotBlank() && value.length <= 2048) }
}

data class PhotoSourceMetadata(val mimeType: String, val bytes: Long, val width: Int, val height: Int)
data class PreparedPhoto(val id: PhotoId, val image: ImageRef, val mimeType: String, val bytes: Long, val width: Int, val height: Int)

enum class PhotoRecordStatus { PREPARING, READY, FAILED, DELETING }
data class SavedPhoto(
    val id: PhotoId, val image: ImageRef, val mimeType: String, val bytes: Long,
    val width: Int, val height: Int, val name: String, val createdAt: Long,
    val status: PhotoRecordStatus = PhotoRecordStatus.READY,
) {
    init { require(name.trim().length in 1..80); require(bytes > 0 && width > 0 && height > 0) }
}
enum class PhotoStoreFailure { NOT_FOUND, INVALID_NAME, STORAGE_FULL, IO_ERROR }
sealed interface PhotoStoreResult {
    data class Saved(val photo: SavedPhoto) : PhotoStoreResult
    data class Failed(val reason: PhotoStoreFailure) : PhotoStoreResult
}

interface PhotoStore {
    suspend fun save(photo: PreparedPhoto, name: String, createdAt: Long): PhotoStoreResult
    suspend fun list(): List<SavedPhoto>
    suspend fun rename(id: PhotoId, name: String): PhotoStoreResult
    suspend fun delete(id: PhotoId): Boolean
    suspend fun recover(): Int
}

class SavePhoto(private val store: PhotoStore) {
    suspend operator fun invoke(photo: PreparedPhoto, name: String, createdAt: Long): PhotoStoreResult {
        val normalized = name.trim()
        if (normalized.isEmpty() || normalized.length > 80) return PhotoStoreResult.Failed(PhotoStoreFailure.INVALID_NAME)
        return store.save(photo, normalized, createdAt)
    }
}

enum class PhotoInputFailure { SOURCE_UNAVAILABLE, UNSUPPORTED_FORMAT, TOO_LARGE, TOO_MANY_PIXELS, INVALID_IMAGE, PREPARATION_FAILED }
sealed interface PhotoInputResult {
    data class Ready(val photo: PreparedPhoto) : PhotoInputResult
    data class Rejected(val reason: PhotoInputFailure) : PhotoInputResult
}

interface ImagePreparationPort {
    suspend fun inspect(source: String): PhotoSourceMetadata?
    suspend fun prepare(source: String, id: PhotoId): ImageRef?
    suspend fun prepareBundled(path: String, id: PhotoId): PreparedPhoto? = null
    fun exists(image: ImageRef): Boolean
    fun delete(image: ImageRef)
    fun createCameraOutput(id: PhotoId): String?
    fun discardCameraOutput(source: String)
}

/** Rejects hostile or oversized input before the platform adapter allocates a decoded bitmap. */
class PreparePhotoInput(private val images: ImagePreparationPort) {
    suspend operator fun invoke(source: String, id: PhotoId): PhotoInputResult {
        if (source.isBlank() || source.length > 4096) return PhotoInputResult.Rejected(PhotoInputFailure.SOURCE_UNAVAILABLE)
        val info = try { images.inspect(source) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
            ?: return PhotoInputResult.Rejected(PhotoInputFailure.SOURCE_UNAVAILABLE)
        val mime = info.mimeType.lowercase().substringBefore(';')
        if (mime !in ACCEPTED_MIME_TYPES) return PhotoInputResult.Rejected(PhotoInputFailure.UNSUPPORTED_FORMAT)
        if (info.bytes <= 0 || info.bytes > MAX_BYTES) return PhotoInputResult.Rejected(PhotoInputFailure.TOO_LARGE)
        if (info.width <= 0 || info.height <= 0) return PhotoInputResult.Rejected(PhotoInputFailure.INVALID_IMAGE)
        if (info.width.toLong() * info.height.toLong() > MAX_PIXELS) return PhotoInputResult.Rejected(PhotoInputFailure.TOO_MANY_PIXELS)
        val ref = try { images.prepare(source, id) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
            ?: return PhotoInputResult.Rejected(PhotoInputFailure.PREPARATION_FAILED)
        if (!images.exists(ref)) {
            images.delete(ref)
            return PhotoInputResult.Rejected(PhotoInputFailure.PREPARATION_FAILED)
        }
        return PhotoInputResult.Ready(PreparedPhoto(id, ref, mime, info.bytes, info.width, info.height))
    }

    fun delete(photo: PreparedPhoto) = images.delete(photo.image)
    fun exists(photo: PreparedPhoto) = images.exists(photo.image)
    fun cameraOutput(id: PhotoId): String? = images.createCameraOutput(id)
    fun discardCameraOutput(source: String) = images.discardCameraOutput(source)

    companion object {
        const val MAX_BYTES = 12L * 1024 * 1024
        const val MAX_PIXELS = 24_000_000L
        val ACCEPTED_MIME_TYPES = setOf("image/jpeg", "image/png", "image/webp")
    }
}
