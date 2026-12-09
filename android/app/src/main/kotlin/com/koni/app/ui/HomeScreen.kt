package com.koni.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.koni.core.AppLanguage
import com.koni.core.SignScope
import com.koni.core.Sign
import com.koni.core.SignRegion
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(viewModel: HomeViewModel, state: HomeUiState, audio: PronunciationViewModel? = null, onLearn: () -> Unit, onNearby: (Sign) -> Unit = {}) {
    val snapshot = state.snapshot
    if (snapshot == null) {
        Box(Modifier.fillMaxSize().testTag("home_loading"), contentAlignment = Alignment.Center) {
            if (state.error == null) CircularProgressIndicator() else Button(onClick = viewModel::reload) { Text("Retry / 다시 시도") }
        }
        return
    }
    val catalog = snapshot.catalog
    val language = snapshot.language
    fun label(key: String) = catalog.label(language, key)
    val scope = rememberCoroutineScope()
    val intro = !snapshot.onboarded
    val today = catalog.signs.first { it.id == state.todayId }
    val meaning = today.localized(language).meaning
    LaunchedEffect(viewModel) {
        viewModel.refreshDate()
        while (true) { delay(30_000); viewModel.refreshDate() }
    }
    fun begin(selection: SignScope) { scope.launch(viewModel.main) { if (viewModel.begin(selection)) onLearn() } }
    Column(Modifier.fillMaxSize().background(Color(0xFFFAF8F3)).testTag(if (intro) "screen_INTRO" else "screen_HOME")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BundledPhoto(viewModel, "brand-logo.png", "koni", Modifier.size(42.dp), ContentScale.Fit)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("koni", style = MaterialTheme.typography.headlineSmall, color = ReferenceInk)
            }
            LanguageMenu(language, state.saving, compact = true) { scope.launch(viewModel.main) { viewModel.changeLanguage(it) } }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("home_list"), contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 0.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val compact = maxWidth < 340.dp
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(label("home_title"), style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge)
                            Text(label("home_title_2"), style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge, color = ReferenceBlue)
                        }
                        BundledPhoto(viewModel, "home-traveler.png", "", Modifier.width(if (compact) 84.dp else 112.dp).height(112.dp)
                            .testTag("home_traveler"), ContentScale.Fit)
                    }
                }
                Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE4E1DA)), shadowElevation = 2.dp) {
                    Column(Modifier.padding(9.dp)) {
                        Box {
                            val framing = DailySignFraming(today.region)
                            BundledPhoto(viewModel, today.imagePath, today.ko,
                                Modifier.fillMaxWidth().height(164.dp).clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant), framing, framing)
                            Surface(Modifier.padding(9.dp), shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = .94f)) {
                                Text(label("sign_photo_label"), Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall, color = ReferenceBlue)
                            }
                        }
                        Row(Modifier.padding(start = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(label("today_sign"), style = MaterialTheme.typography.labelSmall, color = ReferenceMuted)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(today.ko, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("daily_korean"))
                                    Text("→", color = ReferenceBlue)
                                    Text(meaning, style = MaterialTheme.typography.titleMedium, color = ReferenceBlue, modifier = Modifier.testTag("daily_meaning"))
                                }
                            }
                        }
                    }
                }
            }
            }
            item { Text(label("choose_place"), style = MaterialTheme.typography.titleLarge, color = ReferenceInk) }
            items(SignScope.entries.filter { it != SignScope.BRANDS }.chunked(2)) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (selection in row) {
                        val chosen = selection == state.scope
                        Card(onClick = { if (!state.saving) begin(selection) }, modifier = Modifier.weight(1f).testTag("scope_${selection.name}"),
                            colors = CardDefaults.cardColors(containerColor = if (chosen) Color(0xFF34445B) else buddyBackground(selection.ordinal)),
                            border = BorderStroke(1.dp, Color(0xFFE4E1DA)), shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.fillMaxWidth().padding(13.dp)) {
                                Box(Modifier.fillMaxWidth().height(48.dp)) {
                                    Surface(Modifier.size(32.dp).align(Alignment.TopStart), shape = RoundedCornerShape(11.dp), color = Color.White.copy(alpha = if (chosen) .15f else .75f)) {
                                        Box(contentAlignment = Alignment.Center) { ReferenceIcon(selection.artKind(), Modifier.size(19.dp), if (chosen) Color.White else ReferenceBlue) }
                                    }
                                    Text(if (chosen) "✓" else "○", Modifier.align(Alignment.TopEnd), color = if (chosen) Color.White else Color(0xFFC4CCC4))
                                }
                                Spacer(Modifier.height(9.dp))
                                Text(label(selection.labelKey), fontWeight = FontWeight.Bold, color = if (chosen) Color.White else ReferenceInk, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            if (state.error != null) item { Text(nativeText(language, "save_failed"), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("home_error")) }
        }
        if (intro) ReferencePrimary(label("intro_start"), Modifier.padding(horizontal = 20.dp, vertical = 8.dp).testTag("intro_start"), !state.saving) { begin(SignScope.ALL) }
    }
}

@Composable
internal fun LanguageMenu(current: AppLanguage, saving: Boolean, tag: String = "language_menu", compact: Boolean = false, change: (AppLanguage) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, enabled = !saving, modifier = Modifier.testTag(tag)
            .semantics { contentDescription = current.label }) { Text(if (compact) current.code.uppercase(java.util.Locale.ROOT) else current.label) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            AppLanguage.entries.forEach { language ->
                DropdownMenuItem(text = { Text(language.label) }, modifier = Modifier.testTag("language_${language.code}"),
                    onClick = { expanded = false; change(language) })
            }
        }
    }
}

@Composable
private fun BundledPhoto(viewModel: HomeViewModel, path: String, description: String, modifier: Modifier,
    scale: ContentScale, alignment: Alignment = Alignment.TopCenter) {
    val bitmap by produceState<ImageBitmap?>(null, path) {
        value = null
        try {
            val bytes = viewModel.image(path)
            value = withContext(viewModel.computation) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1200) sample *= 2
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }
        } catch (cancelled: CancellationException) { throw cancelled
        } catch (_: Exception) { value = null }
    }
    if (bitmap != null) Image(bitmap!!, contentDescription = description, modifier = modifier, contentScale = scale, alignment = alignment)
    else Box(modifier.background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) { Text(description) }
}

internal data class DailySignFraming(private val region: SignRegion) : ContentScale, Alignment {
    override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
        val cover = ContentScale.Crop.computeScaleFactor(srcSize, dstSize).scaleX
        // Zoom out when a banner crop would cut off part of the sign text.
        val fitText = minOf(dstSize.width / (srcSize.width * region.width),
            dstSize.height / (srcSize.height * region.height)).toFloat()
        val scale = minOf(cover, fitText)
        return ScaleFactor(scale, scale)
    }

    override fun align(size: IntSize, space: IntSize, layoutDirection: LayoutDirection): IntOffset {
        return IntOffset(
            offset(size.width, space.width, region.x + region.width / 2),
            offset(size.height, space.height, region.y + region.height / 2),
        )
    }

    private fun offset(image: Int, frame: Int, center: Double): Int {
        val available = frame - image
        return (frame / 2.0 - image * center).roundToInt()
            .coerceIn(minOf(0, available), maxOf(0, available))
    }
}

internal fun buddyBackground(index: Int): Color = listOf(Color(0xFFECF1F8), Color(0xFFF7EFE5), Color(0xFFF6EBEE), Color(0xFFEAF3EE), Color(0xFFEFEAF7), Color(0xFFECF1F8), Color(0xFFF6EBEE))[index % 7]

internal fun nativeText(language: AppLanguage, key: String): String {
    val copy = when (key) {
        "count" -> listOf("{count}개 간판", "{count} signs", "{count}個の看板", "{count}个标识", "{count}個標示", "{count} biển hiệu")
        "generated" -> listOf("AI 생성 · 학습용 예시", "AI-generated learning example", "AI生成の学習用画像", "AI生成的学习示例", "AI生成的學習範例", "Ảnh minh họa học tập do AI tạo")
        "flow" -> listOf("간판 선택 → 글자와 뜻 확인 → 여행에서 사용", "Choose a sign → Read and understand → Use it on your trip", "看板を選ぶ → 文字と意味を確認 → 旅行で使う", "选择标识 → 确认文字和含义 → 旅行时使用", "選擇標示 → 確認文字和含義 → 旅行時使用", "Chọn biển hiệu → Đọc và hiểu nghĩa → Sử dụng khi du lịch")
        "save_failed" -> listOf("저장하지 못했어요. 다시 시도해 주세요.", "Could not save. Please try again.", "保存できませんでした。もう一度お試しください。", "保存失败，请重试。", "儲存失敗，請重試。", "Không lưu được. Vui lòng thử lại.")
        "nearby_places" -> listOf("주변 장소 찾기", "Find nearby places", "近くの場所を探す", "查找附近地点", "尋找附近地點", "Tìm địa điểm gần đây")
        else -> error("Unknown native copy: $key")
    }
    return copy[language.ordinal]
}
