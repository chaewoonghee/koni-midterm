package com.koni.app

import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.koni.app.ui.PhotoRegionEditor
import com.koni.core.AppLanguage
import com.koni.core.PhotoAdjustment
import com.koni.core.SignRegion
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoRegionEditorTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun previewSelectsAndClearsTextRegionAndProvidesImageAdjustments() {
        val photo = File(compose.activity.cacheDir, "region-test.jpg")
        val bitmap = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888)
        try { photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
        finally { bitmap.recycle() }
        val region = mutableStateOf<SignRegion?>(SignRegion(.2, .2, .4, .3))
        val adjustment = mutableStateOf(PhotoAdjustment.DEFAULT)
        val submitted = mutableStateOf("")
        compose.activityRule.scenario.onActivity { activity ->
            val content = activity.findViewById<ViewGroup>(android.R.id.content)
            content.removeAllViews()
            content.addView(ComposeView(activity).apply {
                setContent { MaterialTheme {
                    PhotoRegionEditor(photo.absolutePath, 400, 200, AppLanguage.KO, region.value, adjustment.value,
                        emptyList(), false, null, false, null, null, {}, {}, { text, _ -> submitted.value = text }, {},
                        { region.value = it }, { adjustment.value = it }, { _, _ -> true }, {})
                } }
            })
        }
        compose.waitUntil(10_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("photo_region_canvas")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("영역 선택됨").assertIsDisplayed()
        compose.onNodeWithTag("photo_text_entry").assertIsDisplayed()
        compose.onNodeWithTag("photo_meaning_entry").assertIsDisplayed()
        compose.onNodeWithTag("photo_register_text").assertIsDisplayed()
        compose.onNodeWithTag("photo_ocr_start").assertIsDisplayed()
        compose.onNodeWithTag("photo_translation_disclosure").assertIsDisplayed()
        compose.onNodeWithTag("photo_text_entry").performTextInput("약국")
        compose.onNodeWithTag("photo_translate").performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals("약국", submitted.value) }
        compose.onNodeWithTag("photo_rotate").assertIsDisplayed()
        compose.onNodeWithTag("photo_rotate").performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals(90, adjustment.value.rotationDegrees) }
        compose.onNodeWithTag("photo_brightness").assertIsDisplayed()
        compose.onNodeWithTag("photo_contrast").assertIsDisplayed()
        compose.onNodeWithTag("photo_region_clear").performClick()
        compose.runOnIdle {
            org.junit.Assert.assertNull(region.value)
            org.junit.Assert.assertEquals(PhotoAdjustment.DEFAULT, adjustment.value)
        }
        compose.onNodeWithText("글자 영역을 드래그하세요").assertIsDisplayed()
        photo.delete()
    }
}
