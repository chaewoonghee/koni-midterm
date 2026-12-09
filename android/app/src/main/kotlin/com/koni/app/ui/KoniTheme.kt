package com.koni.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val KoniColors = lightColorScheme(
    primary = Color(0xFF5268AF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDF0FB),
    onPrimaryContainer = Color(0xFF5268AF),
    secondary = Color(0xFF5268AF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDF0FB),
    onSecondaryContainer = Color(0xFF5268AF),
    surfaceContainerHighest = Color.White,
    background = Color(0xFFFCFCFA),
    onBackground = Color(0xFF2B3447),
    surface = Color.White,
    onSurface = Color(0xFF2B3447),
    onSurfaceVariant = Color(0xFF777F90),
    outlineVariant = Color(0xFFDDE3EA),
)

@Composable
fun KoniTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = KoniColors, typography = Typography(
        headlineLarge = TextStyle(fontSize = 29.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.9).sp),
        headlineMedium = TextStyle(fontSize = 25.sp, lineHeight = 33.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.6).sp),
        headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
        titleLarge = TextStyle(fontSize = 19.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 14.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 22.sp),
        bodySmall = TextStyle(fontSize = 11.sp, lineHeight = 19.sp),
        labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
        labelMedium = TextStyle(fontSize = 11.sp, lineHeight = 17.sp),
        labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 16.sp)
    ), shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp)), content = content)
}
