package com.koni.app

import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.koni.app.ui.KoniTheme
import com.koni.app.ui.NotebookActions
import com.koni.app.ui.PhotoAdjustmentControls
import com.koni.core.AppLanguage
import com.koni.core.PhotoAdjustment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

/** Uses isolated UI callbacks and never creates or removes the user's notebook records. */
@OptIn(ExperimentalTestApi::class)
class QaRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun vietnameseNotebookDeleteIsVisibleAndOperableAtPhoneWidth() {
        var removed = false
        compose.activity.runOnUiThread {
            val root = compose.activity.findViewById<ViewGroup>(android.R.id.content)
            (root.getChildAt(0) as ComposeView).setContent {
                KoniTheme { Box(Modifier.width(280.dp)) {
                    NotebookActions("Đánh dấu đã ghé", "Đánh giá · ghi chú", "Xóa", "qa", {}, {}, { removed = true })
                } }
            }
        }
        compose.onNodeWithTag("notebook_remove_qa").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(removed) }
        val directory = File(compose.activity.getExternalFilesDir(null), "qa-fix-evidence").apply { mkdirs() }
        File(directory, "notebook-vi.png").outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun narrowPhotoHintUsesItsOwnRowAndToolsStillRotateAndReset() {
        var adjustment = PhotoAdjustment.DEFAULT
        compose.activity.runOnUiThread {
            val root = compose.activity.findViewById<ViewGroup>(android.R.id.content)
            (root.getChildAt(0) as ComposeView).setContent {
                KoniTheme { Box(Modifier.width(280.dp).testTag("qa_photo_tools")) {
                    PhotoAdjustmentControls(AppLanguage.KO, null, PhotoAdjustment.DEFAULT, {}, { adjustment = it })
                } }
            }
        }
        val width = compose.onNodeWithTag("qa_photo_tools").fetchSemanticsNode().boundsInRoot.width
        val hint = compose.onNodeWithTag("photo_region_hint").fetchSemanticsNode().boundsInRoot
        assertTrue(hint.width >= width * .95f)
        compose.onNodeWithTag("photo_rotate").performClick()
        compose.runOnIdle { assertEquals(90, adjustment.rotationDegrees) }
        compose.onNodeWithTag("photo_region_clear").performClick()
        compose.runOnIdle { assertEquals(PhotoAdjustment.DEFAULT, adjustment) }
    }
}
