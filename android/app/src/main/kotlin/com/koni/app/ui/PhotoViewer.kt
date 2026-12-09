package com.koni.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.koni.core.AppLanguage
import com.koni.core.Sign
import kotlin.math.roundToInt

@Composable
internal fun PhotoViewer(bitmap: ImageBitmap, sign: Sign, language: AppLanguage, close: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    fun transform(zoom: Float, pan: Offset) {
        if (!zoom.isFinite() || zoom <= 0 || !pan.x.isFinite() || !pan.y.isFinite()) return
        scale = (scale * zoom).coerceIn(1f, 5f)
        val maxX = viewport.width * (scale - 1f) / 2f
        val maxY = viewport.height * (scale - 1f) / 2f
        offset = Offset((offset.x + pan.x).coerceIn(-maxX, maxX), (offset.y + pan.y).coerceIn(-maxY, maxY))
    }
    val transformation = rememberTransformableState { zoom, pan, _ -> transform(zoom, pan) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().testTag("photo_viewer")) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = close, modifier = Modifier.testTag("photo_close")) { Text(learningText(language, "close")) }
                    TextButton(onClick = { scale = 1f; offset = Offset.Zero }, modifier = Modifier.testTag("photo_reset")) { Text(learningText(language, "photo_reset")) }
                }
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().onSizeChanged { viewport = it }
                    .testTag("photo_viewer_image").transformable(transformation)) {
                    Image(bitmap, sign.ko, Modifier.fillMaxSize().graphicsLayer {
                        scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y
                    }, contentScale = ContentScale.Fit)
                }
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { transform(1f / 1.5f, Offset.Zero) }) { Text("−") }
                    Text("${(scale * 100).roundToInt()}%", Modifier.testTag("photo_scale"))
                    TextButton(onClick = { transform(1.5f, Offset.Zero) }, modifier = Modifier.testTag("photo_zoom_in")) { Text("＋") }
                }
                Text(if (sign.generated) nativeText(language, "generated") else sign.photoCredit,
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
