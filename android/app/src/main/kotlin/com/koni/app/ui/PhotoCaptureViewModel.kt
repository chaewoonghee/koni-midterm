package com.koni.app.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koni.core.ImagePreparationPort
import com.koni.core.IdSource
import com.koni.core.PhotoId
import com.koni.core.PhotoInputFailure
import com.koni.core.PhotoInputResult
import com.koni.core.PhotoAdjustment
import com.koni.core.SignRegion
import com.koni.core.PhotoTextRegistration
import com.koni.core.RecognizeKoreanText
import com.koni.core.OcrRequest
import com.koni.core.OcrResult
import com.koni.core.TranslateConfirmedText
import com.koni.core.TranslationResult
import com.koni.core.AppLanguage
import java.nio.charset.StandardCharsets
import java.util.Base64
import com.koni.core.PreparePhotoInput
import com.koni.core.PreparedPhoto
import com.koni.core.PhotoStore
import com.koni.core.PhotoStoreFailure
import com.koni.core.PhotoStoreResult
import com.koni.core.SavedPhoto
import com.koni.core.SavePhoto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PhotoCaptureUiState(
    val photo: PreparedPhoto? = null, val working: Boolean = false, val error: PhotoInputFailure? = null,
    val notice: String? = null, val region: SignRegion? = null, val adjustment: PhotoAdjustment = PhotoAdjustment.DEFAULT,
    val registrations: List<PhotoTextRegistration> = emptyList(), val recognizing: Boolean = false, val ocrResult: OcrResult? = null,
    val translating: Boolean = false, val translationResult: TranslationResult? = null,
    val savedPhotos: List<SavedPhoto> = emptyList(), val savingPhoto: Boolean = false,
    val photoStoreError: PhotoStoreFailure? = null, val currentPhotoSaved: Boolean = false,
)

class PhotoCaptureViewModel(
    private val preparePhoto: PreparePhotoInput,
    private val images: ImagePreparationPort,
    private val ids: IdSource,
    private val main: CoroutineDispatcher,
    private val saved: SavedStateHandle,
    private val recognizeKoreanText: RecognizeKoreanText? = null,
    private val translateConfirmedText: TranslateConfirmedText? = null,
    private val photoStore: PhotoStore? = null,
) : ViewModel() {
    private val mutableState = kotlinx.coroutines.flow.MutableStateFlow(restore())
    val state = mutableState.asStateFlow()
    private var task: Job? = null
    private var revision = 0L
    private var ocrTask: Job? = null
    private var ocrRevision = 0L
    private var translationTask: Job? = null
    private var translationRevision = 0L

    init {
        photoStore?.let { store ->
            viewModelScope.launch(main) {
                runCatching { store.recover(); store.list() }.onSuccess { photos ->
                    mutableState.value = mutableState.value.copy(savedPhotos = photos,
                        currentPhotoSaved = photos.any { it.id == mutableState.value.photo?.id })
                }
            }
        }
    }

    fun refreshSavedPhotos() {
        val store = photoStore ?: return
        viewModelScope.launch(main) {
            runCatching { store.list() }.onSuccess { mutableState.value = mutableState.value.copy(savedPhotos = it) }
        }
    }

    fun saveCurrent(name: String) {
        val store = photoStore ?: return
        val photo = mutableState.value.photo ?: return
        savePhoto(store, photo, name)
    }

    private fun savePhoto(store: PhotoStore, photo: PreparedPhoto, name: String) {
        if (mutableState.value.savingPhoto || mutableState.value.currentPhotoSaved) return
        mutableState.value = mutableState.value.copy(savingPhoto = true, photoStoreError = null)
        viewModelScope.launch(main) {
            val result = SavePhoto(store).invoke(photo, name, System.currentTimeMillis())
            when (result) {
                is PhotoStoreResult.Saved -> {
                    val previous = mutableState.value.savedPhotos.filterNot { it.id == result.photo.id }
                    mutableState.value = mutableState.value.copy(savedPhotos = listOf(result.photo) + previous,
                        savingPhoto = false, photoStoreError = null, currentPhotoSaved = mutableState.value.photo?.id == photo.id)
                }
                is PhotoStoreResult.Failed -> mutableState.value = mutableState.value.copy(savingPhoto = false, photoStoreError = result.reason)
            }
        }
    }

    fun renameSaved(id: PhotoId, name: String) {
        val store = photoStore ?: return
        viewModelScope.launch(main) {
            when (val result = store.rename(id, name)) {
                is PhotoStoreResult.Saved -> mutableState.value = mutableState.value.copy(savedPhotos = mutableState.value.savedPhotos.map { if (it.id == id) result.photo else it })
                is PhotoStoreResult.Failed -> mutableState.value = mutableState.value.copy(photoStoreError = result.reason)
            }
        }
    }

    fun deleteSaved(id: PhotoId) {
        val store = photoStore ?: return
        if (mutableState.value.photo?.id == id && mutableState.value.currentPhotoSaved) {
            cancelTranslation()
            cancelRecognition()
        }
        viewModelScope.launch(main) {
            if (store.delete(id)) {
                val current = mutableState.value
                val deletingCurrent = current.photo?.id == id && current.currentPhotoSaved
                if (deletingCurrent) listOf(KEY_PATH, KEY_ID, KEY_MIME, KEY_BYTES, KEY_WIDTH, KEY_HEIGHT, KEY_REGION_X, KEY_REGION_Y, KEY_REGION_W, KEY_REGION_H, KEY_ROTATION, KEY_BRIGHTNESS, KEY_CONTRAST, KEY_TEXT_ENTRIES).forEach { saved.remove<Any>(it) }
                mutableState.value = current.copy(savedPhotos = current.savedPhotos.filterNot { it.id == id },
                    photo = if (deletingCurrent) null else current.photo, currentPhotoSaved = if (deletingCurrent) false else current.currentPhotoSaved,
                    region = if (deletingCurrent) null else current.region, registrations = if (deletingCurrent) emptyList() else current.registrations)
            }
            else mutableState.value = mutableState.value.copy(photoStoreError = PhotoStoreFailure.IO_ERROR)
        }
    }

    fun openSaved(photo: SavedPhoto) {
        cancelTranslation(); cancelRecognition(); task?.cancel(); revision++
        val prepared = PreparedPhoto(photo.id, photo.image, photo.mimeType, photo.bytes, photo.width, photo.height)
        mutableState.value = PhotoCaptureUiState(photo = prepared, savedPhotos = mutableState.value.savedPhotos, currentPhotoSaved = true)
        persist(prepared); clearEditorSaved()
    }

    fun translateConfirmedText(text: String, language: AppLanguage) {
        val photoId = mutableState.value.photo?.id ?: return
        translationTask?.cancel()
        val token = ++translationRevision
        mutableState.value = mutableState.value.copy(translating = true, translationResult = null)
        translationTask = viewModelScope.launch(main) {
            val result = translateConfirmedText?.invoke(text, language) ?: TranslationResult.Failed
            if (token == translationRevision && mutableState.value.photo?.id == photoId) {
                mutableState.value = mutableState.value.copy(translating = false, translationResult = result)
            }
        }
    }

    fun cancelTranslation() {
        translationRevision++
        translationTask?.cancel(); translationTask = null
        mutableState.value = mutableState.value.copy(translating = false, translationResult = null)
    }

    fun recognize() {
        val photo = mutableState.value.photo ?: return
        ocrTask?.cancel()
        val token = ++ocrRevision
        val request = OcrRequest(photo.id, photo.image, photo.width, photo.height, mutableState.value.region, mutableState.value.adjustment)
        mutableState.value = mutableState.value.copy(recognizing = true, ocrResult = null)
        ocrTask = viewModelScope.launch(main) {
            val result = recognizeKoreanText?.invoke(request) ?: OcrResult.Failed
            if (token == ocrRevision && mutableState.value.photo?.id == photo.id) {
                mutableState.value = mutableState.value.copy(recognizing = false, ocrResult = result)
            }
        }
    }

    fun cancelRecognition() {
        ocrRevision++
        ocrTask?.cancel(); ocrTask = null
        mutableState.value = mutableState.value.copy(recognizing = false, ocrResult = null)
    }

    private fun restore(): PhotoCaptureUiState {
        val path = saved.get<String>(KEY_PATH) ?: return PhotoCaptureUiState()
        val image = runCatching { com.koni.core.ImageRef(path) }.getOrNull() ?: return PhotoCaptureUiState()
        val photo = runCatching {
            PreparedPhoto(
                PhotoId(saved.get<String>(KEY_ID) ?: return PhotoCaptureUiState()), image,
                saved.get<String>(KEY_MIME) ?: return PhotoCaptureUiState(), saved.get<Long>(KEY_BYTES) ?: return PhotoCaptureUiState(),
                saved.get<Int>(KEY_WIDTH) ?: return PhotoCaptureUiState(), saved.get<Int>(KEY_HEIGHT) ?: return PhotoCaptureUiState(),
            )
        }.getOrNull() ?: return PhotoCaptureUiState()
        val region = runCatching {
            val x = saved.get<Double>(KEY_REGION_X) ?: return@runCatching null
            val y = saved.get<Double>(KEY_REGION_Y) ?: return@runCatching null
            val w = saved.get<Double>(KEY_REGION_W) ?: return@runCatching null
            val h = saved.get<Double>(KEY_REGION_H) ?: return@runCatching null
            SignRegion(x, y, w, h)
        }.getOrNull()
        val adjustment = runCatching {
            PhotoAdjustment(saved.get<Int>(KEY_ROTATION) ?: 0, saved.get<Float>(KEY_BRIGHTNESS) ?: 0f, saved.get<Float>(KEY_CONTRAST) ?: 1f)
        }.getOrDefault(PhotoAdjustment.DEFAULT)
        val registrations = restoreRegistrations(photo.id)
        return if (images.exists(image)) PhotoCaptureUiState(photo = photo, region = region, adjustment = adjustment, registrations = registrations)
            else PhotoCaptureUiState(error = PhotoInputFailure.SOURCE_UNAVAILABLE)
    }

    fun cameraOutput(): String? = preparePhoto.cameraOutput(PhotoId(ids.nextId())).also { value -> saved[KEY_CAMERA] = value }

    fun cameraResult(source: String?, success: Boolean) {
        val resultUri = source ?: saved.get<String>(KEY_CAMERA)
        saved.remove<String>(KEY_CAMERA)
        if (!success || resultUri.isNullOrBlank()) {
            resultUri?.let(preparePhoto::discardCameraOutput)
            mutableState.value = mutableState.value.copy(notice = "cancelled")
            return
        }
        choose(resultUri, camera = true)
    }

    fun selectionCancelled() { mutableState.value = mutableState.value.copy(notice = "cancelled") }
    fun cameraUnavailable() { mutableState.value = mutableState.value.copy(notice = "cancelled") }

    fun setRegion(region: SignRegion?) {
        cancelTranslation()
        cancelRecognition()
        mutableState.value = mutableState.value.copy(region = region, ocrResult = null)
        if (region == null) listOf(KEY_REGION_X, KEY_REGION_Y, KEY_REGION_W, KEY_REGION_H).forEach { saved.remove<Any>(it) }
        else { saved[KEY_REGION_X] = region.x; saved[KEY_REGION_Y] = region.y; saved[KEY_REGION_W] = region.width; saved[KEY_REGION_H] = region.height }
    }

    fun setAdjustment(adjustment: PhotoAdjustment) {
        cancelTranslation()
        cancelRecognition()
        mutableState.value = mutableState.value.copy(adjustment = adjustment, ocrResult = null)
        saved[KEY_ROTATION] = adjustment.rotationDegrees; saved[KEY_BRIGHTNESS] = adjustment.brightness; saved[KEY_CONTRAST] = adjustment.contrast
    }

    fun resetRegionEditor() { setRegion(null); setAdjustment(PhotoAdjustment.DEFAULT) }

    fun addRegistration(koreanText: String, meaning: String): Boolean {
        val photo = mutableState.value.photo ?: return false
        val region = mutableState.value.region ?: return false
        if (mutableState.value.registrations.size >= MAX_TEXT_REGISTRATIONS) return false
        val entry = runCatching {
            PhotoTextRegistration(ids.nextId(), photo.id, region, koreanText.trim(), meaning.trim())
        }.getOrNull() ?: return false
        val entries = mutableState.value.registrations + entry
        mutableState.value = mutableState.value.copy(registrations = entries)
        persistRegistrations(entries)
        return true
    }

    fun removeRegistration(id: String) {
        val entries = mutableState.value.registrations.filterNot { it.id == id }
        mutableState.value = mutableState.value.copy(registrations = entries)
        persistRegistrations(entries)
    }

    fun choose(source: String) = choose(source, camera = false)

    /** Opens one bundled lesson photo in the same local OCR/confirmation flow as a camera photo. */
    fun chooseBundled(assetPath: String) {
        cancelTranslation()
        cancelRecognition()
        task?.cancel()
        val token = ++revision
        val id = PhotoId(ids.nextId())
        mutableState.value = mutableState.value.copy(working = true, error = null, notice = null)
        task = viewModelScope.launch(main) {
            val photo = runCatching { images.prepareBundled(assetPath, id) }.getOrNull()
            if (token != revision) {
                photo?.let { images.delete(it.image) }
                return@launch
            }
            if (photo == null || !images.exists(photo.image)) {
                photo?.let { images.delete(it.image) }
                mutableState.value = mutableState.value.copy(working = false, error = PhotoInputFailure.PREPARATION_FAILED)
                return@launch
            }
            releaseTemporaryPhoto()
            persist(photo)
            clearEditorSaved()
            mutableState.value = PhotoCaptureUiState(photo = photo, savedPhotos = mutableState.value.savedPhotos)
        }
    }

    private fun choose(source: String, camera: Boolean) {
        cancelTranslation()
        cancelRecognition()
        task?.cancel()
        val token = ++revision
        mutableState.value = mutableState.value.copy(working = true, error = null, notice = null)
        task = viewModelScope.launch(main) {
            val result = preparePhoto(source, PhotoId(ids.nextId()))
            if (token != revision) {
                (result as? PhotoInputResult.Ready)?.let { ready -> preparePhoto.delete(ready.photo) }
                if (camera) preparePhoto.discardCameraOutput(source)
                return@launch
            }
            if (camera) preparePhoto.discardCameraOutput(source)
            when (result) {
                is PhotoInputResult.Ready -> {
                    releaseTemporaryPhoto()
                    persist(result.photo)
                    clearEditorSaved()
                    mutableState.value = PhotoCaptureUiState(photo = result.photo, savedPhotos = mutableState.value.savedPhotos)
                    if (camera) photoStore?.let { store -> savePhoto(store, result.photo, "간판 사진") }
                }
                is PhotoInputResult.Rejected -> mutableState.value = mutableState.value.copy(working = false, error = result.reason)
            }
        }
    }

    fun clear() {
        cancelTranslation()
        cancelRecognition()
        task?.cancel(); revision++
        releaseTemporaryPhoto()
        listOf(KEY_PATH, KEY_ID, KEY_MIME, KEY_BYTES, KEY_WIDTH, KEY_HEIGHT, KEY_REGION_X, KEY_REGION_Y, KEY_REGION_W, KEY_REGION_H, KEY_ROTATION, KEY_BRIGHTNESS, KEY_CONTRAST, KEY_TEXT_ENTRIES).forEach { saved.remove<Any>(it) }
        mutableState.value = PhotoCaptureUiState(savedPhotos = mutableState.value.savedPhotos)
    }

    private fun releaseTemporaryPhoto() {
        val current = mutableState.value
        current.photo?.takeUnless { photo -> current.savedPhotos.any { it.image == photo.image } }
            ?.let(preparePhoto::delete)
    }

    fun dismissNotice() { mutableState.value = mutableState.value.copy(notice = null) }

    private fun persist(photo: PreparedPhoto) {
        saved[KEY_PATH] = photo.image.value; saved[KEY_ID] = photo.id.value; saved[KEY_MIME] = photo.mimeType
        saved[KEY_BYTES] = photo.bytes; saved[KEY_WIDTH] = photo.width; saved[KEY_HEIGHT] = photo.height
    }

    private fun clearEditorSaved() { listOf(KEY_REGION_X, KEY_REGION_Y, KEY_REGION_W, KEY_REGION_H, KEY_ROTATION, KEY_BRIGHTNESS, KEY_CONTRAST, KEY_TEXT_ENTRIES).forEach { saved.remove<Any>(it) } }

    private fun persistRegistrations(entries: List<PhotoTextRegistration>) {
        saved[KEY_TEXT_ENTRIES] = ArrayList(entries.map { entry ->
            listOf(entry.id, entry.photoId.value, entry.region.x.toString(), entry.region.y.toString(), entry.region.width.toString(), entry.region.height.toString(),
                encode(entry.koreanText), encode(entry.meaning)).joinToString("|")
        })
    }

    private fun restoreRegistrations(photoId: PhotoId): List<PhotoTextRegistration> =
        saved.get<ArrayList<String>>(KEY_TEXT_ENTRIES).orEmpty().mapNotNull { line -> runCatching {
            val fields = line.split('|'); require(fields.size == 8 && fields[1] == photoId.value)
            PhotoTextRegistration(fields[0], photoId, SignRegion(fields[2].toDouble(), fields[3].toDouble(), fields[4].toDouble(), fields[5].toDouble()), decode(fields[6]), decode(fields[7]))
        }.getOrNull() }

    private fun encode(value: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(StandardCharsets.UTF_8))
    private fun decode(value: String) = String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8)

    companion object {
        const val MAX_TEXT_REGISTRATIONS = 50
        private const val KEY_PATH = "photo_path"
        private const val KEY_ID = "photo_id"
        private const val KEY_MIME = "photo_mime"
        private const val KEY_BYTES = "photo_bytes"
        private const val KEY_WIDTH = "photo_width"
        private const val KEY_HEIGHT = "photo_height"
        private const val KEY_REGION_X = "photo_region_x"
        private const val KEY_REGION_Y = "photo_region_y"
        private const val KEY_REGION_W = "photo_region_width"
        private const val KEY_REGION_H = "photo_region_height"
        private const val KEY_ROTATION = "photo_rotation"
        private const val KEY_BRIGHTNESS = "photo_brightness"
        private const val KEY_CONTRAST = "photo_contrast"
        private const val KEY_TEXT_ENTRIES = "photo_text_entries"
        private const val KEY_CAMERA = "camera_uri"
    }
}
