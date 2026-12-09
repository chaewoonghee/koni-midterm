package com.koni.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.koni.core.SignScope

internal val ReferenceBlue = Color(0xFF5268AF)
internal val ReferenceMuted = Color(0xFF777F90)
internal val ReferenceLine = Color(0xFFE2E5EE)
internal val ReferenceInk = Color(0xFF28292C)

@Composable internal fun ReferenceHeader(title: String, onBack: (() -> Unit)? = null) {
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        if (onBack != null) TextButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) { Text("←", fontSize = 24.sp, color = ReferenceInk) }
        Text(title, Modifier.align(Alignment.Center).padding(horizontal = 48.dp, vertical = 12.dp), fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium)
    }
}

@Composable internal fun ReferenceEyebrow(text: String) {
    Text(text, color = Color(0xFFA46750), fontSize = 10.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold)
}

@Composable internal fun ReferencePrimary(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = ReferenceInk, contentColor = Color.White),
        shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(16.dp)) {
        Text(text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

/** Outline artwork follows the HTML icon system; it carries no accessibility label by itself. */
@Composable internal fun ReferenceIcon(kind: String, modifier: Modifier = Modifier, color: Color = ReferenceBlue) {
    Canvas(modifier.size(24.dp)) {
        scale(size.width / 24, size.height / 24, pivot = Offset.Zero) {
            val p = Path().apply {
                when (kind) {
                    "food" -> { moveTo(4f, 2f); lineTo(4f, 10f); moveTo(7f, 2f); lineTo(7f, 10f); moveTo(1f, 2f); lineTo(1f, 7f); quadraticTo(4f, 13f, 7f, 7f); moveTo(4f, 10f); lineTo(4f, 22f); moveTo(19f, 2f); cubicTo(11f, 5f, 11f, 15f, 19f, 13f); moveTo(19f, 2f); lineTo(19f, 22f) }
                    "shops" -> { moveTo(3f, 10f); lineTo(3f, 22f); lineTo(21f, 22f); lineTo(21f, 10f); moveTo(2f, 9f); lineTo(5f, 2f); lineTo(19f, 2f); lineTo(22f, 9f); close(); moveTo(9f, 22f); lineTo(9f, 15f); lineTo(15f, 15f); lineTo(15f, 22f) }
                    "transport" -> { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(4f, 2f, 20f, 18f), 2f, 2f)); moveTo(4f, 10f); lineTo(20f, 10f); moveTo(8f, 18f); lineTo(5f, 23f); moveTo(16f, 18f); lineTo(19f, 23f); moveTo(7f, 14f); lineTo(8f, 14f); moveTo(16f, 14f); lineTo(17f, 14f) }
                    "places" -> { moveTo(2f, 11f); lineTo(12f, 2f); lineTo(22f, 11f); moveTo(5f, 9f); lineTo(5f, 22f); lineTo(19f, 22f); lineTo(19f, 9f); moveTo(10f, 22f); lineTo(10f, 15f); lineTo(14f, 15f); lineTo(14f, 22f) }
                    "notices" -> { addOval(Rect(2f, 2f, 22f, 22f)); moveTo(12f, 5f); lineTo(12f, 12f); lineTo(16f, 15f) }
                    "heart" -> { moveTo(12f, 21f); lineTo(3f, 12f); cubicTo(-1f, 5f, 7f, 0f, 12f, 6f); cubicTo(17f, 0f, 25f, 5f, 21f, 12f); close() }
                    "expand" -> { moveTo(8f,3f); lineTo(3f,3f); lineTo(3f,8f); moveTo(16f,3f); lineTo(21f,3f); lineTo(21f,8f); moveTo(21f,16f); lineTo(21f,21f); lineTo(16f,21f); moveTo(8f,21f); lineTo(3f,21f); lineTo(3f,16f) }
                    "pin" -> { moveTo(12f,23f); cubicTo(0f,11f,2f,1f,12f,1f); cubicTo(22f,1f,24f,11f,12f,23f); close(); addOval(Rect(8f,6f,16f,14f)) }
                    "note" -> { moveTo(5f,2f); lineTo(15f,2f); lineTo(20f,7f); lineTo(20f,22f); lineTo(5f,22f); close(); moveTo(14f,2f); lineTo(14f,8f); lineTo(20f,8f); moveTo(8f,12f); lineTo(16f,12f); moveTo(8f,16f); lineTo(16f,16f) }
                    "camera" -> { moveTo(2f, 6f); lineTo(8f, 6f); lineTo(10f, 2f); lineTo(14f, 2f); lineTo(16f, 6f); lineTo(22f, 6f); lineTo(22f, 22f); lineTo(2f, 22f); close(); addOval(Rect(7f, 9f, 17f, 19f)) }
                    "book" -> { moveTo(12f, 5f); lineTo(12f, 22f); moveTo(12f, 5f); cubicTo(8f, 2f, 4f, 2f, 2f, 4f); lineTo(2f, 21f); cubicTo(5f, 19f, 8f, 19f, 12f, 22f); cubicTo(16f, 19f, 19f, 19f, 22f, 21f); lineTo(22f, 4f); cubicTo(19f, 2f, 16f, 2f, 12f, 5f) }
                    "info" -> { addOval(Rect(2f, 2f, 22f, 22f)); moveTo(12f, 10f); lineTo(12f, 18f); moveTo(12f, 6f); lineTo(12f, 7f) }
                    "settings" -> { addOval(Rect(7f, 7f, 17f, 17f)); moveTo(9f, 1f); lineTo(15f, 1f); lineTo(17f, 5f); lineTo(21f, 6f); lineTo(23f, 12f); lineTo(21f, 18f); lineTo(17f, 19f); lineTo(15f, 23f); lineTo(9f, 23f); lineTo(7f, 19f); lineTo(3f, 18f); lineTo(1f, 12f); lineTo(3f, 6f); lineTo(7f, 5f); close() }
                    "reset" -> { moveTo(20f, 7f); cubicTo(18f, 4f, 15f, 2f, 11f, 2f); cubicTo(5f, 2f, 2f, 7f, 2f, 12f); cubicTo(2f, 18f, 6f, 22f, 12f, 22f); cubicTo(16f, 22f, 19f, 20f, 21f, 17f); moveTo(20f, 2f); lineTo(20f, 7f); lineTo(15f, 7f) }
                    else -> { addRect(Rect(5f, 2f, 19f, 22f)); for (y in listOf(6f, 11f, 16f)) { moveTo(8f, y); lineTo(10f, y); moveTo(14f, y); lineTo(16f, y) } }
                }
            }
            drawPath(p, color, style = Stroke(1.6f, cap = StrokeCap.Round))
        }
    }
}

internal fun SignScope.artKind() = if (this == SignScope.BRANDS) "shops" else category ?: "all"
