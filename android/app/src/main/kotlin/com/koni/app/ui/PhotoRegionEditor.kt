package com.koni.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import com.koni.core.AppLanguage
import com.koni.core.ImageViewport
import com.koni.core.PhotoAdjustment
import com.koni.core.PhotoPoint
import com.koni.core.SignRegion
import com.koni.core.OcrResult
import com.koni.core.TranslationResult
import com.koni.core.SignCatalog
import com.koni.core.LookupRegisteredSignText
import com.koni.core.RegisteredTextLookupResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Temporary crop aid. The selected source-normalized region is handed to the later OCR flow. */
@Composable
internal fun PhotoRegionEditor(
    path: String, width: Int, height: Int, language: AppLanguage, region: SignRegion?, adjustment: PhotoAdjustment,
    registrations: List<com.koni.core.PhotoTextRegistration>, recognizing: Boolean, ocrResult: OcrResult?, translating: Boolean, translationResult: TranslationResult?, catalog: SignCatalog?,
    onRecognize: () -> Unit, onCancelRecognition: () -> Unit, onTranslate: (String, AppLanguage) -> Unit, onCancelTranslation: () -> Unit,
    onRegionChanged: (SignRegion?) -> Unit,
    onAdjustmentChanged: (PhotoAdjustment) -> Unit, onAddRegistration: (String, String) -> Boolean, onRemoveRegistration: (String) -> Unit,
) {
    val bitmap by rememberRotatedPhoto(path, adjustment.rotationDegrees)
    var viewSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }
    var enteredText by remember(path) { mutableStateOf("") }
    var enteredMeaning by remember(path) { mutableStateOf("") }
    val registeredMatch = remember(enteredText, catalog, language) {
        catalog?.let { LookupRegisteredSignText()(enteredText, it, language) } ?: RegisteredTextLookupResult.NoMatch
    }
    val mapper = remember(width, height, viewSize, adjustment.rotationDegrees) {
        if (viewSize.width > 0 && viewSize.height > 0) ImageViewport(width, height, viewSize.width.toDouble(), viewSize.height.toDouble(), adjustment.rotationDegrees) else null
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().testTag("photo_region_editor")) {
        if (bitmap != null) {
            Box(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(12.dp))) {
                androidx.compose.foundation.Image(bitmap!!.asImageBitmap(), photoEditorText(language, "preview"),
                    Modifier.fillMaxSize(), contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.colorMatrix(photoColorMatrix(adjustment.brightness, adjustment.contrast)))
                Canvas(Modifier.fillMaxSize().testTag("photo_region_canvas").onSizeChanged { viewSize = it }.pointerInput(mapper) {
                    detectDragGestures(onDragStart = { dragStart = it; dragEnd = it }, onDrag = { change, _ -> dragEnd = change.position; change.consume() }, onDragEnd = {
                        val active = mapper; val start = dragStart; val end = dragEnd
                        if (active != null && start != null && end != null) onRegionChanged(active.select(
                            PhotoPoint(start.x.toDouble(), start.y.toDouble()), PhotoPoint(end.x.toDouble(), end.y.toDouble()))
                        )
                        dragStart = null; dragEnd = null
                    })
                }) {
                    val active = mapper
                    val rect = dragStart?.let { start -> dragEnd?.let { end -> active?.select(PhotoPoint(start.x.toDouble(), start.y.toDouble()), PhotoPoint(end.x.toDouble(), end.y.toDouble())) } } ?: region
                    rect?.let { normalized ->
                        val display = active?.toDisplay(normalized)
                        if (display != null) {
                            drawRect(Color(0x554A78D0), Offset(display.left.toFloat(), display.top.toFloat()), androidx.compose.ui.geometry.Size(display.width.toFloat(), display.height.toFloat()))
                            drawRect(Color(0xFF315DB8), Offset(display.left.toFloat(), display.top.toFloat()), androidx.compose.ui.geometry.Size(display.width.toFloat(), display.height.toFloat()), style = Stroke(width = 3.dp.toPx()))
                        }
                    }
                }
            }
        } else CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).testTag("photo_region_loading"))
        PhotoAdjustmentControls(language, region, adjustment, onRegionChanged, onAdjustmentChanged)
        Text(photoEditorText(language, "brightness"), style = MaterialTheme.typography.labelSmall)
        Slider(value = adjustment.brightness, onValueChange = { onAdjustmentChanged(adjustment.copy(brightness = it)) }, valueRange = -0.3f..0.3f, modifier = Modifier.testTag("photo_brightness"))
        Text(photoEditorText(language, "contrast"), style = MaterialTheme.typography.labelSmall)
        Slider(value = adjustment.contrast, onValueChange = { onAdjustmentChanged(adjustment.copy(contrast = it)) }, valueRange = 0.7f..1.6f, modifier = Modifier.testTag("photo_contrast"))
        if (recognizing) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.testTag("photo_ocr_progress"))
                Text(photoEditorText(language, "recognizing"))
                OutlinedButton(onClick = onCancelRecognition, modifier = Modifier.testTag("photo_ocr_cancel")) { Text(photoEditorText(language, "cancel")) }
            }
        } else {
            Button(onClick = onRecognize, modifier = Modifier.fillMaxWidth().testTag("photo_ocr_start")) { Text(photoEditorText(language, "recognize")) }
        }
        when (val result = ocrResult) {
            is OcrResult.Candidates -> result.items.forEachIndexed { index, candidate ->
                OutlinedButton(onClick = { enteredText = candidate.text; onRegionChanged(candidate.region) }, modifier = Modifier.fillMaxWidth().testTag("photo_ocr_candidate_$index")) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(candidate.text)
                        if (candidate.uncertain) Text(photoEditorText(language, "review"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            OcrResult.NoText -> Text(photoEditorText(language, "no_text"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            OcrResult.RegionTooLarge -> Text(photoEditorText(language, "region_large"), color = MaterialTheme.colorScheme.error)
            OcrResult.TimedOut -> Text(photoEditorText(language, "timed_out"), color = MaterialTheme.colorScheme.error)
            OcrResult.Failed -> Text(photoEditorText(language, "ocr_failed"), color = MaterialTheme.colorScheme.error)
            null -> Unit
        }
        Text(photoEditorText(language, "manual_entry"), style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(enteredText, { enteredText = it.take(80); onCancelTranslation() }, label = { Text(photoEditorText(language, "korean_text")) },
            enabled = region != null, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("photo_text_entry"))
        when (registeredMatch) {
            is RegisteredTextLookupResult.Match -> Text("${photoEditorText(language, "registered_match")}: ${registeredMatch.text.ko} · ${registeredMatch.displayText}",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("photo_registered_match"))
            RegisteredTextLookupResult.NoMatch -> if (enteredText.isNotBlank()) Text(photoEditorText(language, "registered_no_match"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("photo_registered_no_match"))
        }
        Text(photoEditorText(language, "translation_disclosure"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("photo_translation_disclosure"))
        if (translating) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.testTag("photo_translation_progress"))
                Text(photoEditorText(language, "translating"))
                OutlinedButton(onClick = onCancelTranslation, modifier = Modifier.testTag("photo_translation_cancel")) { Text(photoEditorText(language, "cancel")) }
            }
        } else {
            Button(onClick = { onTranslate(enteredText, language) }, enabled = region != null && enteredText.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag("photo_translate")) { Text(photoEditorText(language, "translate_confirmed")) }
        }
        when (val result = translationResult) {
            is TranslationResult.Success -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(result.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag("photo_translation_result"))
                OutlinedButton(onClick = { enteredMeaning = result.text }, modifier = Modifier.testTag("photo_translation_apply")) {
                    Text(photoEditorText(language, "apply_translation"))
                }
            }
            TranslationResult.Empty -> Text(photoEditorText(language, "translation_empty"), color = MaterialTheme.colorScheme.error)
            TranslationResult.TooLong -> Text(photoEditorText(language, "translation_too_long"), color = MaterialTheme.colorScheme.error)
            TranslationResult.TimedOut -> Text(photoEditorText(language, "translation_timed_out"), color = MaterialTheme.colorScheme.error)
            TranslationResult.Failed -> Text(photoEditorText(language, "translation_failed"), color = MaterialTheme.colorScheme.error)
            null -> Unit
        }
        OutlinedTextField(enteredMeaning, { enteredMeaning = it.take(300) }, label = { Text(photoEditorText(language, "meaning")) },
            enabled = region != null, minLines = 1, maxLines = 3, modifier = Modifier.fillMaxWidth().testTag("photo_meaning_entry"))
        Button(onClick = {
            if (onAddRegistration(enteredText, enteredMeaning)) { enteredText = ""; enteredMeaning = "" }
        }, enabled = region != null && enteredText.isNotBlank() && registrations.size < PhotoCaptureViewModel.MAX_TEXT_REGISTRATIONS,
            modifier = Modifier.fillMaxWidth().testTag("photo_register_text")) {
            Text(photoEditorText(language, "add"))
        }
        if (registrations.isNotEmpty()) {
            Text(photoEditorText(language, "registered_list"), style = MaterialTheme.typography.titleSmall)
            registrations.forEach { entry ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.koreanText, style = MaterialTheme.typography.bodyLarge)
                        if (entry.meaning.isNotBlank()) Text(entry.meaning, style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = { onRemoveRegistration(entry.id) }, modifier = Modifier.testTag("photo_remove_${entry.id}")) { Text(photoEditorText(language, "remove")) }
                }
            }
        }
    }
}

@Composable
private fun rememberRotatedPhoto(path: String, rotation: Int): androidx.compose.runtime.State<Bitmap?> {
    val result = remember(path, rotation) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path, rotation) {
        result.value = withContext(Dispatchers.IO) {
            runCatching {
                val source = BitmapFactory.decodeFile(path) ?: return@runCatching null
                if (rotation == 0) source else {
                    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                    Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true).also { if (it !== source) source.recycle() }
                }
            }.getOrNull()
        }
    }
    return result
}

@Composable internal fun PhotoAdjustmentControls(language: AppLanguage, region: SignRegion?, adjustment: PhotoAdjustment,
    onRegionChanged: (SignRegion?) -> Unit, onAdjustmentChanged: (PhotoAdjustment) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { onAdjustmentChanged(adjustment.rotateClockwise()) }, modifier = Modifier.weight(1f).testTag("photo_rotate")) { Text(photoEditorText(language, "rotate")) }
            OutlinedButton(onClick = { onRegionChanged(null); onAdjustmentChanged(PhotoAdjustment.DEFAULT) }, modifier = Modifier.weight(1f).testTag("photo_region_clear")) { Text(photoEditorText(language, "clear")) }
        }
        Text(region?.let { photoEditorText(language, "selected") } ?: photoEditorText(language, "drag"),
            modifier = Modifier.fillMaxWidth().testTag("photo_region_hint"), style = MaterialTheme.typography.bodySmall)
    }
}

private fun photoColorMatrix(brightness: Float, contrast: Float): ColorMatrix {
    val offset = brightness * 255f
    return ColorMatrix(floatArrayOf(
        contrast, 0f, 0f, 0f, offset, 0f, contrast, 0f, 0f, offset,
        0f, 0f, contrast, 0f, offset, 0f, 0f, 0f, 1f, 0f,
    ))
}

private fun photoEditorText(language: AppLanguage, key: String): String {
    val rows = mapOf(
        "preview" to listOf("선택 영역 미리보기", "Photo region preview", "選択範囲のプレビュー", "所选区域预览", "所選區域預覽", "Xem trước vùng ảnh"),
        "rotate" to listOf("90° 회전", "Rotate 90°", "90°回転", "旋转 90°", "旋轉 90°", "Xoay 90°"),
        "clear" to listOf("초기화", "Reset", "リセット", "重置", "重設", "Đặt lại"),
        "selected" to listOf("영역 선택됨", "Region selected", "範囲を選択しました", "已选择区域", "已選取區域", "Đã chọn vùng"),
        "drag" to listOf("글자 영역을 드래그하세요", "Drag over the text", "文字をドラッグで囲んでください", "拖动框选文字", "拖曳框選文字", "Kéo để chọn vùng chữ"),
        "brightness" to listOf("밝기", "Brightness", "明るさ", "亮度", "亮度", "Độ sáng"),
        "contrast" to listOf("대비", "Contrast", "コントラスト", "对比度", "對比度", "Độ tương phản"),
        "manual_entry" to listOf("확인한 글자 등록", "Save confirmed text", "確認した文字を登録", "保存确认文字", "儲存確認文字", "Lưu chữ đã xác nhận"),
        "korean_text" to listOf("간판 글자", "Sign text", "看板の文字", "招牌文字", "招牌文字", "Chữ trên biển"),
        "meaning" to listOf("뜻 또는 메모 (선택)", "Meaning or note (optional)", "意味・メモ（任意）", "含义或备注（选填）", "含義或備註（選填）", "Nghĩa hoặc ghi chú (không bắt buộc)"),
        "add" to listOf("이 영역의 글자 저장", "Save text for this region", "この範囲の文字を保存", "保存此区域文字", "儲存此區域文字", "Lưu chữ của vùng này"),
        "recognize" to listOf("선택 영역 글자 읽기", "Read text in selected area", "選択範囲を読み取る", "识别所选区域", "辨識所選區域", "Đọc chữ trong vùng đã chọn"),
        "translate_confirmed" to listOf("확인한 글자 번역하기", "Translate confirmed text", "確認した文字を翻訳", "翻译已确认的文字", "翻譯已確認的文字", "Dịch chữ đã xác nhận"),
        "registered_match" to listOf("기존 학습 간판과 일치", "Matches a learning sign", "学習済みの看板と一致", "与学习过的招牌匹配", "與已學看板相符", "Khớp với biển hiệu đã học"),
        "registered_no_match" to listOf("저장된 학습 간판에서 일치 항목을 찾지 못했어요.", "No matching sign in the saved learning photos.", "保存済みの学習写真に一致する看板はありません。", "已保存的学习照片中没有匹配的招牌。", "已儲存的學習照片中沒有相符的招牌。", "Không tìm thấy biển hiệu phù hợp trong ảnh học đã lưu."),
        "translation_disclosure" to listOf("번역을 누르면 확인한 글자만 MyMemory로 전송돼요. 사진은 전송하지 않아요.", "When you translate, only the text you confirmed is sent to MyMemory. Your photo is not uploaded.", "翻訳すると、確認した文字だけがMyMemoryに送信されます。写真は送信されません。", "点击翻译后，仅已确认的文字会发送至MyMemory。照片不会上传。", "按下翻譯後，只有已確認的文字會傳送至MyMemory。照片不會上傳。", "Khi dịch, chỉ phần chữ bạn đã xác nhận được gửi đến MyMemory. Ảnh không được tải lên."),
        "apply_translation" to listOf("뜻 메모에 사용", "Use as meaning note", "意味メモに使う", "用作释义备注", "用作詞義備註", "Dùng làm ghi chú nghĩa"),
        "translating" to listOf("번역을 불러오고 있어요…", "Loading translation…", "翻訳を読み込んでいます…", "正在加载翻译…", "正在載入翻譯…", "Đang tải bản dịch…"),
        "translation_empty" to listOf("먼저 글자를 확인해 주세요.", "Confirm the text first.", "先に文字を確認してください。", "请先确认文字。", "請先確認文字。", "Trước tiên hãy xác nhận nội dung."),
        "translation_too_long" to listOf("글자가 너무 길어요. 500바이트 이하로 줄여 주세요.", "Text is too long. Shorten it to 500 bytes or less.", "文字数が多すぎます。500バイト以下にしてください。", "文字过长，请缩短至500字节以内。", "文字過長，請縮短至500位元組以內。", "Văn bản quá dài. Hãy rút gọn còn tối đa 500 byte."),
        "translation_timed_out" to listOf("번역 시간이 초과됐어요. 연결을 확인하고 다시 시도해 주세요.", "Translation timed out. Check your connection and try again.", "翻訳がタイムアウトしました。接続を確認して再試行してください。", "翻译超时，请检查网络后重试。", "翻譯逾時，請檢查網路後重試。", "Đã hết thời gian dịch. Hãy kiểm tra kết nối rồi thử lại."),
        "translation_failed" to listOf("번역을 불러오지 못했어요. 인터넷 연결을 확인한 뒤 다시 시도해 주세요.", "Couldn't load the translation. Check your connection and try again.", "翻訳を読み込めませんでした。接続を確認して、もう一度お試しください。", "无法加载翻译。请检查网络连接后重试。", "無法載入翻譯。請檢查網路連線後再試一次。", "Không tải được bản dịch. Hãy kiểm tra kết nối rồi thử lại."),
        "recognizing" to listOf("기기에서 한글을 읽고 있어요…", "Reading Korean on this device…", "端末で韓国語を読み取っています…", "正在本机识别韩文…", "正在本機辨識韓文…", "Đang đọc tiếng Hàn trên thiết bị…"),
        "cancel" to listOf("취소", "Cancel", "キャンセル", "取消", "取消", "Hủy"),
        "review" to listOf("정확하지 않을 수 있어요. 사진과 비교해 확인해 주세요.", "May be inaccurate. Check against the photo.", "誤認識の可能性があります。写真と照合してください。", "可能不准确，请对照照片确认。", "可能不準確，請對照照片確認。", "Có thể chưa chính xác. Hãy kiểm tra lại ảnh."),
        "no_text" to listOf("글자를 찾지 못했어요. 영역을 조정하거나 직접 입력해 주세요.", "No text found. Adjust the area or enter it manually.", "文字が見つかりません。範囲を調整するか手入力してください。", "未找到文字。请调整区域或手动输入。", "找不到文字。請調整範圍或手動輸入。", "Không tìm thấy chữ. Hãy chỉnh vùng hoặc nhập thủ công."),
        "timed_out" to listOf("읽는 시간이 길어져 중단했어요. 영역을 좁혀 다시 시도해 주세요.", "Reading took too long. Narrow the area and try again.", "読み取りに時間がかかったため中止しました。範囲を狭めて再試行してください。", "识别超时，请缩小区域后重试。", "辨識逾時，請縮小範圍後重試。", "Đã dừng vì đọc quá lâu. Hãy thu nhỏ vùng rồi thử lại."),
        "ocr_failed" to listOf("글자를 읽지 못했어요. 사진을 조정하거나 직접 입력해 주세요.", "Could not read the text. Adjust the photo or enter it manually.", "文字を読み取れませんでした。写真を調整するか手入力してください。", "无法识别文字，请调整照片或手动输入。", "無法辨識文字，請調整照片或手動輸入。", "Không đọc được chữ. Hãy chỉnh ảnh hoặc nhập thủ công."),
        "region_large" to listOf("선택 영역이 넓어요. 글자 부분만 작게 선택해 주세요.", "The selected area is too large. Select just the text.", "選択範囲が広すぎます。文字の部分だけ選択してください。", "所选区域太大，请缩小到文字部分。", "所選範圍太大，請縮小至文字部分。", "Vùng chọn quá rộng. Hãy chỉ chọn phần chữ."),
        "registered_list" to listOf("이 사진에서 확인한 글자", "Confirmed text in this photo", "この写真で確認した文字", "此照片中已确认的文字", "此照片中已確認的文字", "Chữ đã xác nhận trong ảnh"),
        "remove" to listOf("삭제", "Remove", "削除", "删除", "刪除", "Xóa"),
    )
    return rows.getValue(key)[language.ordinal]
}
