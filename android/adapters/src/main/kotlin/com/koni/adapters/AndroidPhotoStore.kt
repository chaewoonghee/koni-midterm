package com.koni.adapters

import android.content.Context
import android.system.ErrnoException
import android.system.OsConstants
import androidx.room.withTransaction
import com.koni.core.ImageRef
import com.koni.core.PhotoId
import com.koni.core.PhotoRecordStatus
import com.koni.core.PhotoStore
import com.koni.core.PhotoStoreFailure
import com.koni.core.PhotoStoreResult
import com.koni.core.PreparedPhoto
import com.koni.core.SavedPhoto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/** Persistent private photo files coordinated with Room rows and recoverable intermediate states. */
class AndroidPhotoStore(context: Context, private val database: LearningDatabase, private val io: CoroutineDispatcher) : PhotoStore {
    private val app = context.applicationContext
    private val root = File(app.filesDir, "photo-library")

    override suspend fun save(photo: PreparedPhoto, name: String, createdAt: Long): PhotoStoreResult = withContext(io) {
        if (name.trim().length !in 1..80) return@withContext PhotoStoreResult.Failed(PhotoStoreFailure.INVALID_NAME)
        val source = runCatching { File(photo.image.value).canonicalFile }.getOrNull()
            ?: return@withContext PhotoStoreResult.Failed(PhotoStoreFailure.NOT_FOUND)
        val tempRoot = File(app.cacheDir, "photo-inputs").canonicalFile
        if (!source.isFile || !source.path.startsWith(tempRoot.path + File.separator))
            return@withContext PhotoStoreResult.Failed(PhotoStoreFailure.NOT_FOUND)
        try {
            check(root.exists() || root.mkdirs())
            val finalFile = File(root, "${photo.id.value}.img")
            val pendingFile = File(root, "${photo.id.value}.pending")
            if (database.photos().byId(photo.id.value) != null || finalFile.exists())
                return@withContext PhotoStoreResult.Failed(PhotoStoreFailure.IO_ERROR)
            FileInputStream(source).use { input -> FileOutputStream(pendingFile).use { output ->
                input.copyTo(output, 64 * 1024)
                output.fd.sync()
            } }
            val row = SavedPhotoRow(photo.id.value, finalFile.absolutePath, photo.mimeType, pendingFile.length(),
                photo.width, photo.height, name.trim(), createdAt, PhotoRecordStatus.PREPARING.name)
            database.withTransaction { database.photos().insert(row) }
            if (!pendingFile.renameTo(finalFile)) throw java.io.IOException("Atomic photo move failed")
            val ready = row.copy(status = PhotoRecordStatus.READY.name)
            database.withTransaction { database.photos().update(ready) }
            PhotoStoreResult.Saved(ready.toModel())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            runCatching { File(root, "${photo.id.value}.pending").delete() }
            val recovered = runCatching {
                recover()
                database.photos().byId(photo.id.value)?.takeIf { it.status == PhotoRecordStatus.READY.name }
                    ?.takeIf { File(it.path).isFile && File(it.path).length() == it.bytes }
            }.getOrNull()
            if (recovered != null) return@withContext PhotoStoreResult.Saved(recovered.toModel())
            val reason = if (error is ErrnoException && error.errno == OsConstants.ENOSPC || error.message?.contains("space", true) == true)
                PhotoStoreFailure.STORAGE_FULL else PhotoStoreFailure.IO_ERROR
            PhotoStoreResult.Failed(reason)
        }
    }

    override suspend fun list(): List<SavedPhoto> = withContext(io) {
        val safeRoot = root.canonicalPath + File.separator
        database.photos().ready().mapNotNull { row ->
            val file = runCatching { File(row.path).canonicalFile }.getOrNull() ?: return@mapNotNull null
            if (file.path.startsWith(safeRoot) && file.isFile && file.length() == row.bytes) row.toModel() else null
        }
    }

    override suspend fun rename(id: PhotoId, name: String): PhotoStoreResult = withContext(io) {
        val normalized = name.trim()
        if (normalized.length !in 1..80) return@withContext PhotoStoreResult.Failed(PhotoStoreFailure.INVALID_NAME)
        try {
            val dao = database.photos()
            val row = dao.byId(id.value) ?: return@withContext PhotoStoreResult.Failed(PhotoStoreFailure.NOT_FOUND)
            val photoFile = File(row.path).canonicalFile
            if (row.status != PhotoRecordStatus.READY.name || !photoFile.path.startsWith(root.canonicalPath + File.separator) || !photoFile.isFile)
                return@withContext PhotoStoreResult.Failed(PhotoStoreFailure.NOT_FOUND)
            val updated = row.copy(name = normalized)
            database.withTransaction { dao.update(updated) }
            PhotoStoreResult.Saved(updated.toModel())
        } catch (_: Exception) { PhotoStoreResult.Failed(PhotoStoreFailure.IO_ERROR) }
    }

    override suspend fun delete(id: PhotoId): Boolean = withContext(io) {
        val dao = database.photos()
        val row = dao.byId(id.value) ?: return@withContext false
        try {
            database.withTransaction { dao.update(row.copy(status = PhotoRecordStatus.DELETING.name)) }
            val file = File(row.path).canonicalFile
            if (!file.path.startsWith(root.canonicalPath + File.separator)) return@withContext false
            if (file.exists() && !file.delete()) return@withContext false
            database.withTransaction { dao.delete(id.value) }
            true
        } catch (_: Exception) { false }
    }

    /** Reconciles crashes between pending-file copy, PREPARING row, atomic rename, READY, and deletion. */
    override suspend fun recover(): Int = withContext(io) {
        if (!root.exists()) root.mkdirs()
        var recovered = 0
        val dao = database.photos()
        val rows = dao.all()
        rows.forEach { row ->
            val finalFile = File(row.path).canonicalFile
            val safe = finalFile.path.startsWith(root.canonicalPath + File.separator)
            when (row.status) {
                PhotoRecordStatus.PREPARING.name -> {
                    if (safe && finalFile.isFile && finalFile.length() == row.bytes) {
                        dao.update(row.copy(status = PhotoRecordStatus.READY.name)); recovered++
                    } else dao.delete(row.id)
                }
                PhotoRecordStatus.DELETING.name, PhotoRecordStatus.FAILED.name -> {
                    if (!safe || !finalFile.exists() || finalFile.delete()) {
                        dao.delete(row.id); recovered++
                    }
                }
                PhotoRecordStatus.READY.name -> if (!safe || !finalFile.isFile || finalFile.length() != row.bytes) {
                    dao.update(row.copy(status = PhotoRecordStatus.FAILED.name)); recovered++
                }
            }
        }
        root.listFiles()?.filter { it.name.endsWith(".pending") }?.forEach { if (it.delete()) recovered++ }
        recovered
    }

    private fun SavedPhotoRow.toModel() = SavedPhoto(PhotoId(id), ImageRef(path), mimeType, bytes, width, height, name, createdAt,
        runCatching { PhotoRecordStatus.valueOf(status) }.getOrDefault(PhotoRecordStatus.FAILED))
}
