package com.koni.app

import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.koni.adapters.BundledCatalogAdapter
import com.koni.adapters.AndroidCurrentLocation
import com.koni.app.ui.*
import com.koni.core.*
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Renders production components with disposable in-memory records, preserving user data. */
@OptIn(ExperimentalTestApi::class)
class QaLocalizedContentDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun currentLocationCanReturnAnIndoorFixWithoutASearchServer() = runBlocking {
        val point = withTimeout(15_000) { AndroidCurrentLocation(compose.activity).current() }
        assertTrue(point.latitude.isFinite() && point.longitude.isFinite())
        assertTrue(point.accuracyMeters.isFinite() && point.accuracyMeters >= 0)
    }

    private fun catalog() = runBlocking { BundledCatalogAdapter(compose.activity.assets, Dispatchers.IO).load() }
    private fun render(content: @Composable () -> Unit) {
        compose.activity.runOnUiThread {
            val root = compose.activity.findViewById<ViewGroup>(android.R.id.content)
            (root.getChildAt(0) as ComposeView).setContent { KoniTheme { content() } }
        }
        compose.waitForIdle()
    }
    private fun screenshot(name: String) {
        val directory = File(compose.activity.getExternalFilesDir(null), "qa-fix-evidence").apply { mkdirs() }
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        File(directory, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun sourceDisclosuresArePublicAndLocalizedInAllSixLanguages() {
        val catalog = catalog()
        val example = catalog.signs.first { it.generated }
        for (language in AppLanguage.entries) {
            render { PhotoSourcesScreen(catalog, language) }
            compose.onNodeWithTag("photo_source_${example.id}").performScrollTo()
            compose.onAllNodesWithText(generatedPhotoDescription(example, language)).onFirst().assertIsDisplayed()
            if (example.photoPrompt.isNotBlank()) compose.onAllNodesWithText(example.photoPrompt, substring = true).assertCountEquals(0)
            screenshot("source-${language.code}")
        }
    }

    @Test fun savedChineseReviewShowsReviewEditingHeading() {
        val catalog = catalog()
        val placeId = catalog.signs.first().imagePath
        val port = object : PlaceJournalPort {
            override suspend fun review(placeId: String) = PlaceReview(placeId, 5, "QA in-memory review only", 0)
            override suspend fun note(placeId: String): PlaceNote? = null
            override suspend fun saveReview(review: PlaceReview) = error("Unexpected persistent write")
            override suspend fun removeReview(placeId: String) = error("Unexpected persistent write")
            override suspend fun saveNote(note: PlaceNote) = error("Unexpected persistent write")
            override suspend fun removeNote(placeId: String) = error("Unexpected persistent write")
        }
        lateinit var vm: PlaceJournalViewModel
        compose.runOnUiThread { vm = PlaceJournalViewModel(port, SavedStateHandle()); vm.open(placeId) }
        compose.waitUntil(10_000) { vm.state.value.review != null }
        try {
            for (language in listOf(AppLanguage.ZH_CN, AppLanguage.ZH_TW)) {
                render { PlaceJournalScreen(vm, language, catalog) {} }
                compose.onNodeWithText(catalog.label(language, "review_title_edit")).performScrollTo().assertIsDisplayed()
                screenshot("review-${language.code}")
            }
        } finally { compose.runOnUiThread { vm.viewModelScope.cancel() } }
    }

    @Test fun confirmedRestaurantNameIsDisplayedWithoutExternalTranslationInSixLanguages() {
        val catalog = catalog()
        val image = File(compose.activity.cacheDir, "qa-confirmed-translation.jpg")
        val bitmap = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888)
        try { image.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
        finally { bitmap.recycle() }
        val preparation = object : ImagePreparationPort {
            override suspend fun inspect(source: String) = PhotoSourceMetadata("image/jpeg", image.length(), 400, 200)
            override suspend fun prepare(source: String, id: PhotoId) = ImageRef(image.absolutePath)
            override fun exists(imageRef: ImageRef) = image.isFile
            override fun delete(imageRef: ImageRef) = Unit
            override fun createCameraOutput(id: PhotoId): String? = null
            override fun discardCameraOutput(source: String) = Unit
        }
        val networkCalls = AtomicInteger()
        lateinit var vm: PhotoCaptureViewModel
        compose.runOnUiThread {
            vm = PhotoCaptureViewModel(PreparePhotoInput(preparation), preparation, IdSource { "qa-confirmed" },
                Dispatchers.Main.immediate, SavedStateHandle(), translateConfirmedText = TranslateConfirmedText(TranslationPort {
                    networkCalls.incrementAndGet(); error("Verified name must not use external translation")
                }))
            vm.choose("qa://temporary")
        }
        compose.waitUntil(10_000) { vm.state.value.photo != null }
        compose.runOnUiThread { vm.setRegion(SignRegion(.1, .1, .7, .5)) }
        val expected = listOf("Injeong Guksu (Korean noodle shop)", "Injeong Guksu (Korean noodle shop)",
            "インジョングクス（韓国の麺料理店）", "Injeong Guksu（韩国面馆）", "Injeong Guksu（韓國麵店）", "Quán mì Hàn Quốc Injeong Guksu")
        try {
            for (language in AppLanguage.entries) {
                render { val state by vm.state.collectAsStateWithLifecycle(); PhotoCaptureScreen(vm, state, language, catalog) }
                compose.onNodeWithTag("photo_text_entry").performScrollTo().performTextClearance()
                compose.onNodeWithTag("photo_text_entry").performTextInput("인정국 수")
                compose.onNodeWithTag("photo_translate").performScrollTo().performClick()
                compose.waitUntil(10_000) { vm.state.value.translationResult is TranslationResult.Success }
                compose.onNodeWithTag("photo_translation_result").performScrollTo().assertTextEquals(expected[language.ordinal])
                screenshot("translation-${language.code}")
            }
            assertEquals(0, networkCalls.get())
        } finally { compose.runOnUiThread { vm.viewModelScope.cancel() }; image.delete() }
    }
}
