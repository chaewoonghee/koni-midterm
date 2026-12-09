package com.koni.app.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koni.core.*
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LearningScreen(vm: LearningViewModel, state: LearningUiState, home: HomeViewModel, initialLanguage: AppLanguage, audio: PronunciationViewModel? = null, notebook: TravelNotebookViewModel? = null, onQuiz: () -> Unit = {}, onReadPhoto: ((Sign) -> Unit)? = null, onReview: (Sign) -> Unit = {}, onRestaurantGuide: (Sign) -> Unit = {}, onNearby: (Sign) -> Unit = {}, onHome: () -> Unit) {
    val homeState by home.state.collectAsStateWithLifecycle()
    val language = homeState.snapshot?.language ?: initialLanguage
    val catalog = state.catalog
    val stored = state.stored
    val notebookState by (notebook?.state ?: remember { kotlinx.coroutines.flow.MutableStateFlow(NotebookUiState()) }).collectAsStateWithLifecycle()
    if (catalog == null || stored == null) {
        var confirmRecovery by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxSize().testTag("screen_LEARN").padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.error == "corrupt_learning" && catalog != null) {
                Text(catalog.label(language, "recovery_line1"), style = MaterialTheme.typography.headlineSmall)
                Text(catalog.label(language, "recovery_line2"), style = MaterialTheme.typography.headlineSmall)
                Text(catalog.label(language, "recovery_line3"))
                Text(catalog.label(language, "recovery_line4"))
                OutlinedButton(onClick = vm::reload, enabled = !state.saving, modifier = Modifier.testTag("corrupt_learning_retry")) {
                    Text(learningText(language, "retry"))
                }
                Button(onClick = { confirmRecovery = true }, enabled = !state.saving, modifier = Modifier.testTag("corrupt_learning_reset")) {
                    Text(catalog.label(language, "reset_learning"))
                }
                if (confirmRecovery) AlertDialog(
                    onDismissRequest = { confirmRecovery = false },
                    title = { Text(catalog.label(language, "reset_learning")) },
                    text = { Text(catalog.label(language, "recovery_line3") + " " + catalog.label(language, "recovery_line4")) },
                    confirmButton = {
                        TextButton(onClick = { confirmRecovery = false; vm.recoverCorruptLearning() },
                            enabled = !state.saving, modifier = Modifier.testTag("confirm_corrupt_learning_reset")) {
                            Text(catalog.label(language, "reset_learning"))
                        }
                    },
                    dismissButton = { TextButton(onClick = { confirmRecovery = false }) { Text(learningText(language, "cancel")) } },
                )
            } else if (state.error == null) CircularProgressIndicator()
            else { Text(nativeText(language, "save_failed")); Button(onClick = vm::reload) { Text(learningText(language, "retry")) } }
        }
        return
    }
    val label: (String) -> String = { catalog.label(language, it) }
    Column(Modifier.fillMaxSize().testTag("screen_LEARN")) {
        if (state.error != null) {
            Surface(color = MaterialTheme.colorScheme.errorContainer) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(if (state.error == "conflict") learningText(language, "conflict") else nativeText(language, "save_failed"))
                    Row {
                        TextButton(onClick = vm::retry, enabled = !state.saving, modifier = Modifier.testTag("save_retry")) { Text(learningText(language, "retry")) }
                        TextButton(onClick = vm::cancelFailed, enabled = !state.saving) { Text(learningText(language, "reload")) }
                    }
                }
            }
        }
        if (homeState.error != null) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.testTag("language_save_error")) {
                Text(nativeText(language, "save_failed"), Modifier.fillMaxWidth().padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        val session = stored.learning.session
        if (!state.showLesson || session == null) {
            ReferenceLearnPicker(catalog, stored, language, !state.saving && state.error == null, onQuiz, vm::open, onHome)
        } else if (session.status == SessionStatus.RESULT) {
            LearningResultScreen(vm, session, catalog, language, !state.saving && state.error == null, onQuiz, onHome)
        } else {
            val sign = catalog.signs.firstOrNull { it.id == session.ids.getOrNull(session.cursor) }
            if (sign == null) {
                Text(learningText(language, "reload")); Button(onClick = vm::reload) { Text(learningText(language, "retry")) }
                return@Column
            }
            val target = stored.learning.target()
            var swipeSettling by remember(target) { mutableStateOf(false) }
            val enabled = !state.saving && state.error == null && !swipeSettling
            val scope = rememberCoroutineScope()
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = vm::picker, enabled = enabled, modifier = Modifier.testTag("lesson_close").semantics { contentDescription = label("study_close") }) { Text("×") }
                Text("${session.cursor} / ${session.ids.size} ${label("completed")}", Modifier.weight(1f).testTag("lesson_progress"), style = MaterialTheme.typography.labelMedium)
                LanguageMenu(language, homeState.saving, "lesson_language_menu", compact = true) {
                    scope.launch(home.main) { home.changeLanguage(it) }
                }
                TextButton(onClick = vm::undo, enabled = enabled && session.undo != null, modifier = Modifier.semantics { contentDescription = label("undo_last") }) { Text("↶") }
            }
            LinearProgressIndicator(progress = { session.cursor.toFloat() / session.ids.size }, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(3.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                if (RestaurantGuideRules.isAvailable(sign)) IconButton(onClick = { onRestaurantGuide(sign) }, enabled = enabled,
                    modifier = Modifier.size(44.dp).border(1.dp, ReferenceLine, CircleShape).testTag("open_restaurant_guide").semantics { contentDescription = label("restaurant_say") }) { ReferenceIcon("food") }
                IconButton(onClick = { notebook?.toggle(sign) }, enabled = enabled && notebook != null,
                    modifier = Modifier.size(44.dp).border(1.dp, ReferenceLine, CircleShape).testTag("notebook_heart").semantics { contentDescription = label("heart") }) {
                    if (notebookState.places.any { it.placeId == sign.imagePath }) Text("♥", color = ReferenceBlue, style = MaterialTheme.typography.titleLarge)
                    else ReferenceIcon("heart", Modifier.size(23.dp))
                }
                if (NearbyPlacesRules.profile(sign) != null) IconButton(onClick = { onNearby(sign) }, enabled = enabled,
                    modifier = Modifier.size(44.dp).background(Color(0xFFEDF1FF), CircleShape).testTag("open_nearby_places").semantics { contentDescription = nativeText(language, "nearby_places") }) {
                    ReferenceIcon("pin")
                }
                IconButton(onClick = { onReview(sign) }, enabled = enabled, modifier = Modifier.size(44.dp).border(1.dp, ReferenceLine, CircleShape).testTag("open_place_review").semantics { contentDescription = label("sample_review") }) {
                    ReferenceIcon("note", Modifier.size(22.dp))
                }
            }

            val density = LocalDensity.current.density
            var dragOffset by remember(target) { mutableFloatStateOf(0f) }
            var dragging by remember(target) { mutableStateOf(false) }
            val settledOffset = remember(target) { Animatable(0f) }
            val displayedOffset = if (dragging) dragOffset else settledOffset.value
            var cardWidth by remember { mutableFloatStateOf(1f) }
            LaunchedEffect(state.error) {
                if (state.error != null && swipeSettling) {
                    settledOffset.animateTo(0f, spring())
                    swipeSettling = false
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                .onSizeChanged { cardWidth = it.width.toFloat().coerceAtLeast(1f) }.clip(RoundedCornerShape(26.dp))
                .learningSwipe(target, stored.ratingLayout, enabled, density,
                    onDrag = { dragging = true; dragOffset = it },
                    onRelease = { rating ->
                        swipeSettling = true
                        val releasedOffset = dragOffset
                        scope.launch {
                            settledOffset.snapTo(releasedOffset)
                            dragging = false
                            if (rating == null) {
                                settledOffset.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 450f))
                                swipeSettling = false
                            } else {
                                val destination = cardWidth * 1.15f * if (releasedOffset > 0f) 1f else -1f
                                settledOffset.animateTo(destination, tween(220, easing = FastOutSlowInEasing))
                                vm.rate(target, rating)
                            }
                        }
                    }, onCancel = { dragging = false; dragOffset = 0f })) {
                val nextSign = session.ids.getOrNull(session.cursor + 1)?.let { id -> catalog.signs.firstOrNull { it.id == id } }
                if (nextSign != null) Card(Modifier.fillMaxSize().graphicsLayer {
                    val progress = (abs(displayedOffset) / cardWidth).coerceIn(0f, 1f)
                    scaleX = 0.96f + 0.04f * progress
                    scaleY = scaleX
                }.clearAndSetSemantics {}, shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val previewHeight = maxHeight
                        Column(Modifier.fillMaxSize()) {
                            Text(nextSign.ko, Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            LessonPhoto(home, nextSign, language, (previewHeight - 136.dp).coerceAtLeast(0.dp), showControls = false) {}
                        }
                    }
                }
                Card(Modifier.fillMaxSize().graphicsLayer {
                    translationX = displayedOffset
                    rotationZ = (displayedOffset / cardWidth).coerceIn(-1f, 1f) * 3f
                }, shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                    val viewportHeight = maxHeight
                    key(sign.id) {
                        val scroll = rememberScrollState()
                        Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("lesson_scroll")) {
                            Column(Modifier.fillMaxWidth().heightIn(min = viewportHeight)) {
                            Text(sign.ko, Modifier.padding(horizontal = 14.dp, vertical = 12.dp).testTag("lesson_card_title"),
                                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            LessonPhoto(home, sign, language, (viewportHeight - 136.dp).coerceAtLeast(0.dp)) { vm.skip(target) }
                            Row(Modifier.fillMaxWidth().background(Color(0xFFF4F6FC)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (onReadPhoto != null) OutlinedButton(onClick = { onReadPhoto(sign) }, modifier = Modifier.testTag("read_lesson_photo"),
                                    shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                                    Text(learningText(language, "read_sign"), style = MaterialTheme.typography.labelMedium)
                                }
                                Spacer(Modifier.weight(1f))
                            }
                            }
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(sign.ko, Modifier.weight(1f, fill = false).alignByBaseline().testTag("lesson_word"),
                                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                        Text(sign.reading, Modifier.weight(1f, fill = false).alignByBaseline(), color = ReferenceBlue,
                                            fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    PronunciationButton(audio, sign, catalog, language)
                                }
                                HorizontalDivider()
                                Text(sign.localized(language).meaning, Modifier.testTag("lesson_meaning"), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                                Text(sign.localized(language).context, style = MaterialTheme.typography.bodyLarge)
                                LearningDetails(sign, catalog, language)
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val ratings = if (stored.ratingLayout == RatingLayout.REVIEW_LEFT) listOf(Rating.REVIEW_AGAIN, Rating.KNOWN) else listOf(Rating.KNOWN, Rating.REVIEW_AGAIN)
                ratings.forEach { rating ->
                    FilledTonalButton(onClick = { vm.rate(target, rating) }, enabled = enabled,
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = if (rating == Rating.KNOWN) Color(0xFFDFE7FF) else Color(0xFFF0F1F4),
                            contentColor = if (rating == Rating.KNOWN) ReferenceBlue else Color(0xFF505765)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, ReferenceLine),
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("rating_${rating.name}"), shape = RoundedCornerShape(14.dp)) {
                        Text(label(if (rating == Rating.KNOWN) "know_it" else "review_again"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    state.resumeChoice?.let { requested ->
        AlertDialog(onDismissRequest = vm::dismissResume, title = { Text(learningText(language, "resume_title")) },
            text = { Text(label(stored.learning.session?.scope?.labelKey ?: requested.labelKey)) },
            confirmButton = { TextButton(onClick = vm::resume, enabled = !state.saving, modifier = Modifier.testTag("resume_learning")) { Text(learningText(language, "resume")) } },
            dismissButton = { TextButton(onClick = vm::restart, enabled = !state.saving) { Text(learningText(language, "restart")) } })
    }
}

private fun Modifier.learningSwipe(target: LearningTarget, layout: RatingLayout, enabled: Boolean, density: Float,
    onDrag: (Float) -> Unit, onRelease: (Rating?) -> Unit, onCancel: () -> Unit): Modifier =
    pointerInput(target, layout, enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // A child button owns its press. Do not turn its drag into a card judgment.
            awaitPointerEvent(PointerEventPass.Final)
            if (down.isConsumed) return@awaitEachGesture
            var horizontal = false
            var vertical = false
            var dx = 0f
            var dy = 0f
            var released = false
            try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                dx = change.position.x - down.position.x
                dy = change.position.y - down.position.y
                if (!horizontal && !vertical) {
                    if (abs(dx) > viewConfiguration.touchSlop && abs(dx) > 1.4f * abs(dy)) horizontal = true
                    else if (abs(dy) > viewConfiguration.touchSlop) vertical = true
                }
                if (horizontal) {
                    change.consume()
                    onDrag(dx)
                }
            } while (event.changes.any { it.id == down.id && it.pressed })
            if (horizontal && !vertical) {
                released = true
                onRelease(LearningGesture.rating(dx / density, dy / density, layout))
            }
            } finally {
                if (!released) onCancel()
            }
        }
    }

private val lessonPhotoCache = android.util.LruCache<String, ImageBitmap>(3)

@Composable
private fun LessonPhoto(home: HomeViewModel, sign: Sign, language: AppLanguage, minimumHeight: Dp = 0.dp, showControls: Boolean = true, skip: () -> Unit) {
    var failed by remember(sign.imagePath) { mutableStateOf(false) }
    var expanded by remember(sign.id) { mutableStateOf(false) }
    val bitmap by produceState<ImageBitmap?>(lessonPhotoCache.get(sign.imagePath), sign.imagePath) {
        value = lessonPhotoCache.get(sign.imagePath)
        if (value != null) return@produceState
        try {
            val bytes = home.image(sign.imagePath)
            value = withContext(home.computation) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1200) sample *= 2
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }
            failed = value == null
            value?.let { lessonPhotoCache.put(sign.imagePath, it) }
        } catch (cancelled: CancellationException) { throw cancelled
        } catch (_: Exception) { failed = true }
    }
    if (bitmap != null) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val photoHeight = (maxWidth * .9f).coerceAtMost(390.dp).coerceAtLeast(minimumHeight)
        Box(Modifier.fillMaxWidth().height(photoHeight).background(Color(0xFFD5D4CF))) {
            Image(bitmap!!, sign.ko, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Canvas(Modifier.fillMaxSize().testTag("registered_sign_region").semantics {
                contentDescription = learningText(language, "registered_region") + ": " + sign.ko
            }) {
                val viewport = ImageViewport(bitmap!!.width, bitmap!!.height, size.width.toDouble(), size.height.toDouble())
                val bounds = viewport.toDisplay(sign.region)
                val center = Offset((bounds.left + bounds.width / 2).toFloat(), (bounds.top + bounds.height / 2).toFloat())
                val radius = (maxOf(bounds.width, bounds.height) * .56).toFloat().coerceAtLeast(28.dp.toPx())
                // Keep the original sign readable: dim only outside its circular focus area.
                val shade = androidx.compose.ui.graphics.Path().apply {
                    fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                    addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, size))
                    addOval(androidx.compose.ui.geometry.Rect(center - Offset(radius, radius), center + Offset(radius, radius)))
                }
                drawPath(shade, Color.Black.copy(alpha = .2f))
                drawCircle(Color.White, radius, center, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                drawCircle(ReferenceBlue, radius + 1.5.dp.toPx(), center, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
            if (showControls) FilledTonalIconButton(onClick = { expanded = true }, colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color.White), modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).testTag("photo_zoom")
                .semantics { contentDescription = learningText(language, "photo_expand") }) { ReferenceIcon("expand", color = ReferenceInk) }
        }
        }
        if (expanded) PhotoViewer(bitmap!!, sign, language) { expanded = false }
    }
    else Column(Modifier.fillMaxWidth().heightIn(min = 160.dp).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!failed) CircularProgressIndicator()
        else { Text(learningText(language, "photo_failed")); OutlinedButton(onClick = skip, modifier = Modifier.testTag("skip_photo")) { Text(learningText(language, "skip")) } }
    }
}

internal fun learningText(language: AppLanguage, key: String): String {
    val values = when (key) {
        "close" -> listOf("닫기", "Close", "閉じる", "关闭", "關閉", "Đóng")
        "photo_expand" -> listOf("사진 확대", "Enlarge photo", "写真を拡大", "放大照片", "放大照片", "Phóng to ảnh")
        "registered_region" -> listOf("등록된 글자 영역", "Registered text region", "登録済み文字の範囲", "已登记文字区域", "已登錄文字區域", "Vùng chữ đã đăng ký")
        "photo_reset" -> listOf("원래 크기로", "Reset view", "元のサイズに戻す", "重置视图", "重設檢視", "Đặt lại chế độ xem")
        "return" -> listOf("이전 위치로", "Return to previous position", "元の位置に戻る", "返回原位置", "返回原位置", "Quay lại vị trí trước")
        "example" -> listOf("한국어 예문", "Korean example", "韓国語の例文", "韩语例句", "韓語例句", "Ví dụ tiếng Hàn")
        "example_reading" -> listOf("읽는 법", "Pronunciation", "読み方", "读音", "讀音", "Cách đọc")
        "example_meaning" -> listOf("뜻", "Meaning", "意味", "意思", "意思", "Ý nghĩa")
        "result_title" -> listOf("학습 결과", "Session results", "学習結果", "学习结果", "學習結果", "Kết quả bài học")
        "skipped" -> listOf("사진 건너뜀", "Photos skipped", "スキップした写真", "跳过的照片", "略過的照片", "Ảnh đã bỏ qua")
        "next_round" -> listOf("다음 학습 시작", "Start the next session", "次の学習を始める", "开始下一轮学习", "開始下一輪學習", "Bắt đầu bài học tiếp theo")
        "practice" -> listOf("자유 연습", "Free practice", "自由練習", "自由练习", "自由練習", "Luyện tập tự do")
        "resume_title" -> listOf("진행 중인 학습이 있어요", "You have a saved session", "学習の続きがあります", "有尚未完成的学习", "有尚未完成的學習", "Bạn có bài học đang dở")
        "resume" -> listOf("이어서 학습", "Continue", "続ける", "继续学习", "繼續學習", "Học tiếp")
        "restart" -> listOf("선택한 종류로 새로 시작", "Start the selected topic", "選んだ種類で始める", "开始所选类别", "開始所選類別", "Bắt đầu chủ đề đã chọn")
        "retry" -> listOf("다시 시도", "Try again", "再試行", "重试", "重試", "Thử lại")
        "reload" -> listOf("기록 다시 불러오기", "Reload saved progress", "保存した記録を読み込む", "重新加载学习记录", "重新載入學習記錄", "Tải lại tiến độ đã lưu")
        "conflict" -> listOf("기록이 변경되어 최신 상태를 불러왔어요.", "Progress changed. The latest saved state was loaded.", "記録が変わったため最新の状態を読み込みました。", "记录已更改，已加载最新状态。", "記錄已變更，已載入最新狀態。", "Tiến độ đã thay đổi. Đã tải trạng thái mới nhất.")
        "photo_failed" -> listOf("사진을 불러오지 못했어요.", "The photo could not be loaded.", "写真を読み込めませんでした。", "无法加载照片。", "無法載入照片。", "Không tải được ảnh.")
        "read_sign" -> listOf("다른 글자 선택", "Choose a different sign", "別の文字を選ぶ", "选择其他文字", "選擇其他文字", "Chọn chữ khác")
        "skip" -> listOf("이 사진 건너뛰기", "Skip this photo", "この写真をスキップ", "跳过此照片", "略過此照片", "Bỏ qua ảnh này")
        else -> error("Unknown learning copy: $key")
    }
    return values[language.ordinal]
}

internal fun romanizeKorean(text: String): String = runCatching {
    android.icu.text.Transliterator.getInstance("Hangul-Latin").transliterate(text)
}.getOrDefault(text)
