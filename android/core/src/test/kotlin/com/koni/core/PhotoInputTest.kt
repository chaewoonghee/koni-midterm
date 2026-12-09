package com.koni.core

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CancellationException
import org.junit.Assert.*
import org.junit.Test

class PhotoInputTest {
    private class FakeImages(var metadata: PhotoSourceMetadata? = PhotoSourceMetadata("image/jpeg", 1024, 4000, 3000)) : ImagePreparationPort {
        var inspectCalls = 0
        var prepareCalls = 0
        var hasFile = false
        var disappearAfterPrepare = false
        var output: String? = "content://camera/output"
        var failInspect = false
        override suspend fun inspect(source: String): PhotoSourceMetadata? { inspectCalls++; if (failInspect) throw CancellationException(); return metadata }
        override suspend fun prepare(source: String, id: PhotoId): ImageRef? { prepareCalls++; hasFile = true; return ImageRef("/cache/${id.value}.jpg") }
        override fun exists(image: ImageRef) = hasFile && !disappearAfterPrepare
        override fun delete(image: ImageRef) { hasFile = false }
        override fun createCameraOutput(id: PhotoId) = output
        override fun discardCameraOutput(source: String) = Unit
    }

    @Test fun acceptsJpegAtBothResourceLimitsAndOnlyThenDecodes() = runBlocking {
        val images = FakeImages(PhotoSourceMetadata("image/jpeg", PreparePhotoInput.MAX_BYTES, 6000, 4000))
        val result = PreparePhotoInput(images)("content://photo/1", PhotoId("test"))
        assertTrue(result is PhotoInputResult.Ready)
        assertEquals(1, images.prepareCalls)
    }

    @Test fun rejectsUnsupportedMimeAndMisleadingExtensionBeforeDecode() = runBlocking {
        val images = FakeImages(PhotoSourceMetadata("application/pdf", 100, 100, 100))
        assertEquals(PhotoInputFailure.UNSUPPORTED_FORMAT,
            (PreparePhotoInput(images)("content://photo/sign.jpg", PhotoId("test")) as PhotoInputResult.Rejected).reason)
        assertEquals(0, images.prepareCalls)
    }

    @Test fun rejectsOversizeAndMoreThan24MegapixelsBeforeDecode() = runBlocking {
        for (metadata in listOf(
            PhotoSourceMetadata("image/png", PreparePhotoInput.MAX_BYTES + 1, 10, 10),
            PhotoSourceMetadata("image/webp", 100, 6001, 4000),
        )) {
            val images = FakeImages(metadata)
            assertTrue(PreparePhotoInput(images)("content://photo/1", PhotoId("test")) is PhotoInputResult.Rejected)
            assertEquals(0, images.prepareCalls)
        }
    }

    @Test fun rejectsEmptyMalformedAndMissingSourcesWithoutCreatingImage() = runBlocking {
        for (metadata in listOf(null, PhotoSourceMetadata("image/jpeg", 0, 1, 1), PhotoSourceMetadata("image/jpeg", 1, 0, 1))) {
            val images = FakeImages(metadata)
            assertTrue(PreparePhotoInput(images)("content://photo/1", PhotoId("test")) is PhotoInputResult.Rejected)
            assertEquals(0, images.prepareCalls)
        }
        val images = FakeImages()
        assertEquals(PhotoInputFailure.SOURCE_UNAVAILABLE,
            (PreparePhotoInput(images)(" ", PhotoId("test")) as PhotoInputResult.Rejected).reason)
    }

    @Test fun reportsFailureIfPreparedFileDisappearsAndExposesCameraDestination() = runBlocking {
        val images = FakeImages().apply { disappearAfterPrepare = true }
        assertEquals(PhotoInputFailure.PREPARATION_FAILED,
            (PreparePhotoInput(images)("content://photo/1", PhotoId("test")) as PhotoInputResult.Rejected).reason)
        assertEquals("content://camera/output", PreparePhotoInput(images).cameraOutput(PhotoId("camera")))
    }

    @Test fun propagatesCoroutineCancellationInsteadOfShowingItAsAPhotoError() = runBlocking {
        val images = FakeImages().apply { failInspect = true }
        try { PreparePhotoInput(images)("content://photo/1", PhotoId("test")); fail("Cancellation must propagate") }
        catch (_: CancellationException) { }
        assertEquals(0, images.prepareCalls)
    }
}
