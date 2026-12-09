package com.koni.adapters

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.koni.core.PhotoId
import com.koni.core.PhotoInputFailure
import com.koni.core.PhotoInputResult
import com.koni.core.PreparePhotoInput
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidImagePreparationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val adapter = AndroidImagePreparation(context, Dispatchers.IO)

    @Test fun cameraUriIsCopiedToBoundedPrivatePreviewAndCanBeDeleted() = runBlocking {
        val source = adapter.createCameraOutput(PhotoId("camera-normal"))!!
        val bitmap = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888)
        context.contentResolver.openOutputStream(Uri.parse(source))!!.use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
        bitmap.recycle()

        assertNotNull("source metadata unavailable: size=${File(File(context.cacheDir, "photo-inputs"), Uri.parse(source).lastPathSegment!!).length()}, mime=${context.contentResolver.getType(Uri.parse(source))}", adapter.inspect(source))
        val result = PreparePhotoInput(adapter)(source, PhotoId("prepared-normal"))
        adapter.discardCameraOutput(source)
        assertTrue("photo preparation failed: $result", result is PhotoInputResult.Ready)
        assertTrue("photo preparation failed after EXIF: $result", result is PhotoInputResult.Ready)
        val photo = (result as PhotoInputResult.Ready).photo
        assertTrue(photo.image.value.startsWith(File(context.cacheDir, "photo-inputs").canonicalPath))
        val decoded = BitmapFactory.decodeFile(photo.image.value)!!
        assertEquals(300, decoded.width); assertEquals(200, decoded.height); decoded.recycle()
        assertTrue(adapter.exists(photo.image))
        PreparePhotoInput(adapter).delete(photo)
        assertFalse(adapter.exists(photo.image))
    }

    @Test fun actualContentSignatureOverridesJpgNameAndRejectsNonImage() = runBlocking {
        val source = adapter.createCameraOutput(PhotoId("camera-fake"))!!
        context.contentResolver.openOutputStream(Uri.parse(source))!!.use { it!!.write("<html>not an image".toByteArray()) }
        val result = PreparePhotoInput(adapter)(source, PhotoId("prepared-fake"))
        adapter.discardCameraOutput(source)
        assertEquals(PhotoInputFailure.UNSUPPORTED_FORMAT, (result as PhotoInputResult.Rejected).reason)
    }

    @Test fun exifRotationIsAppliedToPreparedPhoto() = runBlocking {
        val source = adapter.createCameraOutput(PhotoId("camera-exif"))!!
        val bitmap = Bitmap.createBitmap(40, 80, Bitmap.Config.ARGB_8888)
        context.contentResolver.openOutputStream(Uri.parse(source))!!.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        bitmap.recycle()
        val name = Uri.parse(source).lastPathSegment!!
        val file = File(File(context.cacheDir, "photo-inputs"), name)
        ExifInterface(file).apply { setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString()); saveAttributes() }
        val inspected = adapter.inspect(source)!!
        assertEquals(80, inspected.width); assertEquals(40, inspected.height)
        val result = PreparePhotoInput(adapter)(source, PhotoId("prepared-exif"))
        adapter.discardCameraOutput(source)
        val photo = (result as PhotoInputResult.Ready).photo
        val decoded = BitmapFactory.decodeFile(photo.image.value)!!
        assertEquals(80, decoded.width); assertEquals(40, decoded.height); decoded.recycle()
        PreparePhotoInput(adapter).delete(photo)
    }

    @Test fun bundledLearningPhotoIsCopiedToPrivateTemporaryOcrInput() = runBlocking {
        val photo = adapter.prepareBundled("generated/natural-pharmacy.jpg", PhotoId("bundled-photo"))!!
        assertTrue(adapter.exists(photo.image))
        assertTrue(photo.image.value.startsWith(File(context.cacheDir, "photo-inputs").canonicalPath))
        assertEquals("image/jpeg", photo.mimeType)
        assertTrue(photo.width > 0 && photo.height > 0 && photo.bytes > 0)
        val decoded = BitmapFactory.decodeFile(photo.image.value)!!
        assertEquals(photo.width, decoded.width); assertEquals(photo.height, decoded.height); decoded.recycle()
        adapter.delete(photo.image)
        assertFalse(adapter.exists(photo.image))
        assertNull(adapter.prepareBundled("../private.jpg", PhotoId("unsafe-photo")))
    }
}
