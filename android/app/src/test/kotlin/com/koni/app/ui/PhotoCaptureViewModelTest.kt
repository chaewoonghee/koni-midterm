package com.koni.app.ui

import androidx.lifecycle.SavedStateHandle
import com.koni.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PhotoCaptureViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private class FakeImages : ImagePreparationPort {
        var metadata = PhotoSourceMetadata("image/jpeg", 100, 200, 100)
        val files = mutableSetOf<String>()
        val discarded = mutableListOf<String>()
        override suspend fun inspect(source: String) = metadata
        override suspend fun prepare(source: String, id: PhotoId): ImageRef = ImageRef("cache/${id.value}.jpg").also { files += it.value }
        override suspend fun prepareBundled(path: String, id: PhotoId) =
            PreparedPhoto(id, ImageRef("cache/${id.value}.jpg").also { files += it.value }, "image/jpeg", 100, 200, 100)
        override fun exists(image: ImageRef) = image.value in files
        override fun delete(image: ImageRef) { files -= image.value }
        override fun createCameraOutput(id: PhotoId) = "content://camera/${id.value}"
        override fun discardCameraOutput(source: String) { discarded += source }
    }
    private class FakePhotoStore : PhotoStore {
        val items = mutableListOf<SavedPhoto>()
        override suspend fun save(photo: PreparedPhoto, name: String, createdAt: Long): PhotoStoreResult {
            val item = SavedPhoto(photo.id, ImageRef("library/${photo.id.value}.jpg"), photo.mimeType, photo.bytes, photo.width, photo.height, name, createdAt)
            items.removeAll { it.id == photo.id }; items.add(item); return PhotoStoreResult.Saved(item)
        }
        override suspend fun list() = items.toList()
        override suspend fun rename(id: PhotoId, name: String): PhotoStoreResult {
            val index = items.indexOfFirst { it.id == id }
            if (index < 0) return PhotoStoreResult.Failed(PhotoStoreFailure.NOT_FOUND)
            val updated = items[index].copy(name = name); items[index] = updated; return PhotoStoreResult.Saved(updated)
        }
        override suspend fun delete(id: PhotoId): Boolean = items.removeAll { it.id == id }
        override suspend fun recover() = 0
    }
    private lateinit var images: FakeImages
    private lateinit var saved: SavedStateHandle
    private lateinit var viewModel: PhotoCaptureViewModel
    private lateinit var photoStore: FakePhotoStore
    private var nextId = 0
    private val ids = IdSource { "test-${++nextId}" }
    private var ocr: suspend (OcrRequest) -> List<OcrCandidate> = { emptyList() }
    private var translate: suspend (TranslationRequest) -> String? = { "meaning" }

    @Before fun setUp() {
        Dispatchers.setMain(dispatcher)
        images = FakeImages(); saved = SavedStateHandle()
        photoStore = FakePhotoStore()
        ocr = { emptyList() }
        translate = { "meaning" }
        viewModel = PhotoCaptureViewModel(PreparePhotoInput(images), images, ids, dispatcher, saved,
            RecognizeKoreanText(KoreanOcrPort { request -> ocr(request) }), TranslateConfirmedText(TranslationPort { request -> translate(request) }), photoStore)
    }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun successfulReplacementReleasesOldTemporaryFileOnlyAfterNewPhotoIsReady() = runTest(dispatcher) {
        viewModel.choose("content://picker/first")
        advanceUntilIdle()
        val first = viewModel.state.value.photo!!
        images.metadata = PhotoSourceMetadata("image/png", 200, 300, 200)
        viewModel.choose("content://picker/second")
        advanceUntilIdle()
        val second = viewModel.state.value.photo!!
        assertNotEquals(first.id, second.id)
        assertFalse(images.exists(first.image)); assertTrue(images.exists(second.image))
        assertEquals("image/png", second.mimeType)
    }

    @Test fun clearingOrReplacingAnArchivedPhotoKeepsItsLibraryRecordAndFile() = runTest(dispatcher) {
        viewModel.choose("content://picker/manual"); advanceUntilIdle()
        viewModel.saveCurrent("간판"); advanceUntilIdle()
        val record = photoStore.items.single()
        images.files += record.image.value
        viewModel.openSaved(record)
        viewModel.clear()
        assertEquals(listOf(record), viewModel.state.value.savedPhotos)
        assertTrue(images.exists(record.image))
        assertNull(viewModel.state.value.photo)
        viewModel.openSaved(record)
        viewModel.choose("content://picker/replacement"); advanceUntilIdle()
        assertTrue(images.exists(record.image))
        assertEquals(listOf(record), viewModel.state.value.savedPhotos)
    }

    @Test fun invalidReplacementKeepsExistingPhotoAndCancelDoesNotChangeIt() = runTest(dispatcher) {
        viewModel.choose("content://picker/first"); advanceUntilIdle()
        val first = viewModel.state.value.photo!!
        images.metadata = PhotoSourceMetadata("application/pdf", 10, 1, 1)
        viewModel.choose("content://picker/invalid"); advanceUntilIdle()
        assertEquals(first, viewModel.state.value.photo)
        assertEquals(PhotoInputFailure.UNSUPPORTED_FORMAT, viewModel.state.value.error)
        viewModel.selectionCancelled()
        assertEquals(first, viewModel.state.value.photo)
    }

    @Test fun leavingPhotoScreenDismissesOnlyTheTransientCancellationNotice() = runTest(dispatcher) {
        viewModel.choose("content://picker/first"); advanceUntilIdle()
        val photo = viewModel.state.value.photo
        viewModel.selectionCancelled()
        assertEquals("cancelled", viewModel.state.value.notice)
        viewModel.dismissNotice()
        assertNull(viewModel.state.value.notice)
        assertEquals(photo, viewModel.state.value.photo)
    }

    @Test fun cancelledCameraCleansItsPrivateStagingFile() {
        val output = viewModel.cameraOutput()!!
        viewModel.cameraResult(output, false)
        assertEquals(listOf(output), images.discarded)
        assertFalse(viewModel.state.value.working)
    }

    @Test fun cameraPhotoIsAutoSavedButPickedPhotoWaitsForExplicitSave() = runTest(dispatcher) {
        viewModel.choose("content://picker/manual"); advanceUntilIdle()
        assertTrue(photoStore.items.isEmpty())
        viewModel.saveCurrent("  선택 사진  "); advanceUntilIdle()
        assertEquals("선택 사진", photoStore.items.single().name)
        viewModel.cameraResult("content://camera/shot", true); advanceUntilIdle()
        assertEquals(2, photoStore.items.size)
        assertEquals("간판 사진", photoStore.items.last().name)
        assertTrue(viewModel.state.value.currentPhotoSaved)
    }

    @Test fun savedPhotoCanBeRenamedDeletedAndReopenedWithoutDeletingTemporarySource() = runTest(dispatcher) {
        viewModel.choose("content://picker/manual"); advanceUntilIdle()
        val temp = viewModel.state.value.photo!!
        viewModel.saveCurrent("약국"); advanceUntilIdle()
        val record = photoStore.items.single()
        viewModel.renameSaved(record.id, "약국 입구"); advanceUntilIdle()
        assertEquals("약국 입구", viewModel.state.value.savedPhotos.single().name)
        viewModel.openSaved(viewModel.state.value.savedPhotos.single())
        assertTrue(viewModel.state.value.currentPhotoSaved)
        assertTrue(images.exists(temp.image))
        ocr = { kotlinx.coroutines.awaitCancellation() }
        viewModel.recognize(); runCurrent()
        assertTrue(viewModel.state.value.recognizing)
        viewModel.deleteSaved(record.id); advanceUntilIdle()
        assertTrue(viewModel.state.value.savedPhotos.isEmpty())
        assertNull(viewModel.state.value.photo)
        assertFalse(viewModel.state.value.recognizing)
        assertTrue(images.exists(temp.image))
    }

    @Test fun savedTemporaryPhotoIsRestoredOnlyWhileTheFileExists() = runTest(dispatcher) {
        viewModel.choose("content://picker/first"); advanceUntilIdle()
        val path = viewModel.state.value.photo!!.image.value
        val newViewModel = PhotoCaptureViewModel(PreparePhotoInput(images), images, ids, dispatcher, saved)
        assertEquals(path, newViewModel.state.value.photo!!.image.value)
        images.files.clear()
        val expired = PhotoCaptureViewModel(PreparePhotoInput(images), images, ids, dispatcher, saved)
        assertNull(expired.state.value.photo)
        assertEquals(PhotoInputFailure.SOURCE_UNAVAILABLE, expired.state.value.error)
    }

    @Test fun selectedRegionAndAdjustmentsRestoreWithItsPhotoAndClearTogether() = runTest(dispatcher) {
        viewModel.choose("content://picker/first"); advanceUntilIdle()
        val region = SignRegion(.1, .2, .3, .4)
        val adjustment = PhotoAdjustment.DEFAULT.rotateClockwise().copy(brightness = .2f, contrast = 1.4f)
        viewModel.setRegion(region); viewModel.setAdjustment(adjustment)
        val restored = PhotoCaptureViewModel(PreparePhotoInput(images), images, ids, dispatcher, saved)
        assertEquals(region, restored.state.value.region)
        assertEquals(adjustment, restored.state.value.adjustment)
        restored.clear()
        val cleared = PhotoCaptureViewModel(PreparePhotoInput(images), images, ids, dispatcher, saved)
        assertNull(cleared.state.value.photo); assertNull(cleared.state.value.region)
        assertEquals(PhotoAdjustment.DEFAULT, cleared.state.value.adjustment)
    }

    @Test fun correctedPhotoTextIsBoundToPhotoAndRegionAndRestoresLocally() = runTest(dispatcher) {
        viewModel.choose("content://picker/first"); advanceUntilIdle()
        val photoId = viewModel.state.value.photo!!.id
        viewModel.setRegion(SignRegion(.15, .25, .4, .2))
        assertTrue(viewModel.addRegistration("안녕하세요", "Hello"))
        assertFalse(viewModel.addRegistration(" ", ""))
        val entry = viewModel.state.value.registrations.single()
        assertEquals(photoId, entry.photoId); assertEquals(SignRegion(.15, .25, .4, .2), entry.region)
        assertEquals("안녕하세요", entry.koreanText); assertEquals("Hello", entry.meaning)

        val restored = PhotoCaptureViewModel(PreparePhotoInput(images), images, ids, dispatcher, saved)
        assertEquals(listOf(entry), restored.state.value.registrations)
        restored.removeRegistration(entry.id)
        assertTrue(restored.state.value.registrations.isEmpty())
        val withoutEntry = PhotoCaptureViewModel(PreparePhotoInput(images), images, ids, dispatcher, saved)
        assertTrue(withoutEntry.state.value.registrations.isEmpty())
    }

    @Test fun registrationCountIsBoundedPerTemporaryPhoto() = runTest(dispatcher) {
        viewModel.choose("content://picker/first"); advanceUntilIdle()
        viewModel.setRegion(SignRegion(.1, .1, .2, .2))
        repeat(PhotoCaptureViewModel.MAX_TEXT_REGISTRATIONS) { index -> assertTrue(viewModel.addRegistration("글자$index", "")) }
        assertFalse(viewModel.addRegistration("초과", ""))
        assertEquals(PhotoCaptureViewModel.MAX_TEXT_REGISTRATIONS, viewModel.state.value.registrations.size)
    }

    @Test fun recognitionUsesSelectedPhotoRegionAndAdjustmentThenShowsUnconfirmedCandidates() = runTest(dispatcher) {
        viewModel.choose("content://picker/first"); advanceUntilIdle()
        val region = SignRegion(.1, .2, .3, .2)
        val adjustment = PhotoAdjustment.DEFAULT.rotateClockwise().copy(contrast = 1.4f)
        viewModel.setRegion(region); viewModel.setAdjustment(adjustment)
        var seen: OcrRequest? = null
        ocr = { request -> seen = request; listOf(OcrCandidate("안녕", SignRegion(.12, .22, .1, .05), .3f)) }
        viewModel.recognize(); advanceUntilIdle()
        assertEquals(region, seen?.region); assertEquals(adjustment, seen?.adjustment)
        val candidate = (viewModel.state.value.ocrResult as OcrResult.Candidates).items.single()
        assertTrue(candidate.uncertain)
        assertFalse(viewModel.state.value.recognizing)
    }

    @Test fun lateRecognitionFromPreviousPhotoCannotReplaceNewPhotoState() = runTest(dispatcher) {
        viewModel.choose("content://picker/first"); advanceUntilIdle()
        val firstPath = viewModel.state.value.photo!!.image.value
        val pending = CompletableDeferred<List<OcrCandidate>>()
        ocr = { pending.await() }
        viewModel.recognize(); runCurrent()
        assertTrue(viewModel.state.value.recognizing)
        viewModel.choose("content://picker/second"); advanceUntilIdle()
        pending.complete(listOf(OcrCandidate("늦은 결과", SignRegion(.1, .1, .2, .1), .9f)))
        advanceUntilIdle()
        assertNotEquals(firstPath, viewModel.state.value.photo?.image?.value)
        assertNull(viewModel.state.value.ocrResult)
        assertFalse(viewModel.state.value.recognizing)
    }

    @Test fun translationSendsConfirmedInputForSelectedLanguageAndShowsSeparateResult() = runTest(dispatcher) {
        viewModel.choose("content://picker/first"); advanceUntilIdle()
        viewModel.setRegion(SignRegion(.1, .1, .2, .2))
        var seen: TranslationRequest? = null
        translate = { seen = it; "Pharmacy" }
        viewModel.translateConfirmedText(" 약국 ", AppLanguage.EN); advanceUntilIdle()
        assertEquals(TranslationRequest("약국", AppLanguage.EN), seen)
        assertEquals(TranslationResult.Success("Pharmacy"), viewModel.state.value.translationResult)
        assertNull(viewModel.state.value.error) // translation failure/status is kept separate from OCR/photo input
    }

    @Test fun staleTranslationIsDiscardedWhenPhotoChanges() = runTest(dispatcher) {
        viewModel.choose("content://picker/first"); advanceUntilIdle()
        viewModel.setRegion(SignRegion(.1, .1, .2, .2))
        val pending = CompletableDeferred<String?>()
        translate = { pending.await() }
        viewModel.translateConfirmedText("약국", AppLanguage.EN); runCurrent()
        assertTrue(viewModel.state.value.translating)
        viewModel.choose("content://picker/second"); advanceUntilIdle()
        pending.complete("stale")
        advanceUntilIdle()
        assertNull(viewModel.state.value.translationResult)
        assertFalse(viewModel.state.value.translating)
    }

    @Test fun learningPhotoOpensInTheSameOcrFlowAndCanBeCleared() = runTest(dispatcher) {
        viewModel.chooseBundled("generated/natural-pharmacy.jpg"); advanceUntilIdle()
        val photo = viewModel.state.value.photo!!
        assertEquals(200, photo.width)
        assertTrue(images.exists(photo.image))
        viewModel.setRegion(SignRegion(.2, .2, .3, .2))
        ocr = { listOf(OcrCandidate("약국", SignRegion(.22, .22, .12, .08), .9f)) }
        viewModel.recognize(); advanceUntilIdle()
        assertEquals("약국", (viewModel.state.value.ocrResult as OcrResult.Candidates).items.single().text)
        viewModel.clear()
        assertNull(viewModel.state.value.photo)
        assertFalse(images.exists(photo.image))
    }
}
