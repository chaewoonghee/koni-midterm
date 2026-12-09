package com.koni.core

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SavePhotoTest {
    private class Store : PhotoStore {
        var saves = 0
        var name = ""
        override suspend fun save(photo: PreparedPhoto, name: String, createdAt: Long): PhotoStoreResult {
            saves++; this.name = name
            return PhotoStoreResult.Saved(SavedPhoto(photo.id, photo.image, photo.mimeType, photo.bytes, photo.width, photo.height, name, createdAt))
        }
        override suspend fun list() = emptyList<SavedPhoto>()
        override suspend fun rename(id: PhotoId, name: String) = PhotoStoreResult.Failed(PhotoStoreFailure.NOT_FOUND)
        override suspend fun delete(id: PhotoId) = false
        override suspend fun recover() = 0
    }

    @Test fun invalidNameNeverReachesPersistentStore() = runBlocking {
        val store = Store(); val useCase = SavePhoto(store)
        val photo = PreparedPhoto(PhotoId("photo-1"), ImageRef("/tmp/photo.jpg"), "image/jpeg", 100, 20, 10)
        assertEquals(PhotoStoreResult.Failed(PhotoStoreFailure.INVALID_NAME), useCase(photo, "  ", 1))
        assertEquals(PhotoStoreResult.Failed(PhotoStoreFailure.INVALID_NAME), useCase(photo, "x".repeat(81), 1))
        assertEquals(0, store.saves)
    }

    @Test fun nameIsTrimmedAndValidNameIsSaved() = runBlocking {
        val store = Store(); val useCase = SavePhoto(store)
        val photo = PreparedPhoto(PhotoId("photo-2"), ImageRef("/tmp/photo.jpg"), "image/jpeg", 100, 20, 10)
        val result = useCase(photo, "  약국 간판  ", 42)
        assertEquals("약국 간판", store.name)
        assertEquals("약국 간판", (result as PhotoStoreResult.Saved).photo.name)
        assertEquals(1, store.saves)
    }
}
