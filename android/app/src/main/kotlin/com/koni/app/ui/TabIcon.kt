package com.koni.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.koni.app.navigation.TopLevelTab

@Composable
internal fun TabIcon(tab: TopLevelTab) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(25.dp)) {
        scale(size.width / 24f, size.height / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            val path = Path().apply {
                when (tab) {
                    TopLevelTab.HOME -> { moveTo(3f, 11f); lineTo(12f, 3f); lineTo(21f, 11f); moveTo(5f, 10f); lineTo(5f, 21f); lineTo(10f, 21f); lineTo(10f, 15f); lineTo(14f, 15f); lineTo(14f, 21f); lineTo(19f, 21f); lineTo(19f, 10f) }
                    TopLevelTab.LEARN -> { moveTo(12f, 5f); lineTo(12f, 21f); moveTo(12f, 5f); cubicTo(8f, 3f, 5f, 3f, 2f, 4f); lineTo(2f, 20f); cubicTo(5f, 19f, 8f, 19f, 12f, 21f); cubicTo(16f, 19f, 19f, 19f, 22f, 20f); lineTo(22f, 4f); cubicTo(19f, 3f, 16f, 3f, 12f, 5f) }
                    TopLevelTab.CAPTURE -> { moveTo(3f, 6f); lineTo(8f, 6f); lineTo(10f, 3f); lineTo(14f, 3f); lineTo(16f, 6f); lineTo(21f, 6f); lineTo(21f, 21f); lineTo(3f, 21f); close(); addOval(androidx.compose.ui.geometry.Rect(8f, 9f, 16f, 17f)) }
                    TopLevelTab.NOTEBOOK -> { moveTo(12f, 21f); lineTo(3f, 12f); cubicTo(-1f, 5f, 7f, 0f, 12f, 6f); cubicTo(17f, 0f, 25f, 5f, 21f, 12f); close() }
                    TopLevelTab.MORE -> { addOval(androidx.compose.ui.geometry.Rect(3f, 11f, 5f, 13f)); addOval(androidx.compose.ui.geometry.Rect(11f, 11f, 13f, 13f)); addOval(androidx.compose.ui.geometry.Rect(19f, 11f, 21f, 13f)) }
                }
            }
            drawPath(path, color, style = Stroke(1.6f))
        }
    }
}
