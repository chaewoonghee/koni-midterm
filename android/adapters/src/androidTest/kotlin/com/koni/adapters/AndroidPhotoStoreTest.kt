package com.koni.adapters

import androidx.test.platform.app.InstrumentationRegistry
import com.koni.core.ImageRef
import com.koni.core.PhotoId
import com.koni.core.PhotoStoreFailure
import com.koni.core.PhotoStoreResult
import com.koni.core.PreparedPhoto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AndroidPhotoStoreTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun savedPhotoSurvivesListingRenameAndDeletionWithoutTouchingAnotherPhoto() = runBlocking {
        val dbName = "photo-store-${System.nanoTime()}.db"
        val firstId = "phase13-first-${System.nanoTime()}"
        val secondId = "phase13-second-${System.nanoTime()}"
        context.deleteDatabase(dbName)
        val learning = RoomLearningStore.open(context, Dispatchers.IO, dbName)
        val store = learning.photoStore()
        val staging = File(context.cacheDir, "photo-inputs").apply { mkdirs() }
        val firstFile = File(staging, "phase13-first-${System.nanoTime()}.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val secondFile = File(staging, "phase13-second-${System.nanoTime()}.jpg").apply { writeBytes(byteArrayOf(5, 6, 7, 8, 9)) }
        val foreignId = "phase13-foreign-${System.nanoTime()}"
        try {
            val first = PreparedPhoto(PhotoId(firstId), ImageRef(firstFile.canonicalPath), "image/jpeg", 4, 20, 10)
            val second = PreparedPhoto(PhotoId(secondId), ImageRef(secondFile.canonicalPath), "image/jpeg", 5, 20, 10)
            val firstSaved = store.save(first, "간판 사진", 1)
            assertTrue("First save result: $firstSaved", firstSaved is PhotoStoreResult.Saved)
            val secondSaved = store.save(second, "다른 사진", 2)
            assertTrue("Second save result: $secondSaved", secondSaved is PhotoStoreResult.Saved)
            learning.photoDatabaseForTesting().photos().insert(SavedPhotoRow(foreignId, firstFile.absolutePath, "image/jpeg", 4, 20, 10, "outside", 3, "READY"))
            assertFalse(store.list().any { it.id.value == foreignId })
            assertEquals(PhotoStoreFailure.NOT_FOUND, (store.rename(PhotoId(foreignId), "outside") as PhotoStoreResult.Failed).reason)
            assertTrue(firstFile.exists())
            learning.photoDatabaseForTesting().photos().delete(foreignId)
            val listed = store.list()
            assertEquals(listOf("다른 사진", "간판 사진"), listed.map { it.name })
            assertEquals(5L, File(listed.first().image.value).length())
            val renamed = store.rename(first.id, "  약국  ")
            assertEquals("약국", (renamed as PhotoStoreResult.Saved).photo.name)
            assertEquals(PhotoStoreFailure.INVALID_NAME, (store.rename(first.id, " ") as PhotoStoreResult.Failed).reason)
            assertTrue(store.delete(first.id))
            assertFalse(File(listed.last().image.value).exists())
            assertTrue(File(listed.first().image.value).exists())
            assertEquals(listOf("다른 사진"), store.list().map { it.name })
        } finally {
            store.delete(PhotoId(firstId)); store.delete(PhotoId(secondId))
            firstFile.delete(); secondFile.delete()
            learning.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test fun preparingRowsRecoverToReadyOnlyWhenTheFinalFileIsComplete() = runBlocking {
        val dbName = "photo-recovery-${System.nanoTime()}.db"
        context.deleteDatabase(dbName)
        val learning = RoomLearningStore.open(context, Dispatchers.IO, dbName)
        val store = learning.photoStore()
        val root = File(context.filesDir, "photo-library").apply { mkdirs() }
        val valid = File(root, "phase13-recover.img").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        try {
            learning.photoDatabaseForTesting().photos().insert(SavedPhotoRow("phase13-recover", valid.absolutePath, "image/jpeg", 3, 10, 10, "recovered", 1, "PREPARING"))
            learning.photoDatabaseForTesting().photos().insert(SavedPhotoRow("phase13-missing", File(root, "missing.img").absolutePath, "image/jpeg", 3, 10, 10, "missing", 2, "PREPARING"))
            store.recover()
            assertEquals(listOf("recovered"), store.list().map { it.name })
            assertFalse(learning.photoDatabaseForTesting().photos().byId("phase13-missing") != null)
        } finally { valid.delete(); learning.close(); context.deleteDatabase(dbName) }
    }
}
