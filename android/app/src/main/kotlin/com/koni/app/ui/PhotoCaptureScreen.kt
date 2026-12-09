package com.koni.app.ui

import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.Surface
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.koni.core.AppLanguage
import com.koni.core.PhotoId
import com.koni.core.PhotoInputFailure
import com.koni.core.SignCatalog

@Composable
fun PhotoCaptureScreen(viewModel: PhotoCaptureViewModel, state: PhotoCaptureUiState, language: AppLanguage, catalog: SignCatalog? = null, onHome: (() -> Unit)? = null, openLibrary: Boolean = false) {
    LaunchedEffect(language) { viewModel.cancelTranslation() }
    DisposableEffect(viewModel) { onDispose { viewModel.dismissNotice() } }
    var pendingCamera by rememberSaveable { mutableStateOf("") }
    var launcherUnavailable by remember { mutableStateOf(false) }
    var photoName by rememberSaveable { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<PhotoId?>(null) }
    val renameValues = remember { mutableStateMapOf<String, String>() }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        viewModel.cameraResult(pendingCamera, success)
        pendingCamera = ""
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) viewModel.selectionCancelled() else viewModel.choose(uri.toString())
    }
    var libraryOpen by rememberSaveable { mutableStateOf(openLibrary) }
    LaunchedEffect(openLibrary) { libraryOpen = openLibrary }
    Column(Modifier.fillMaxSize().testTag("screen_CAPTURE")) {
        ReferenceHeader(if (libraryOpen) photoText(language, "library_heading") else catalog?.label(language, "camera_title") ?: photoText(language, "heading"),
            { if (libraryOpen) libraryOpen = false else onHome?.invoke() })
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (!libraryOpen) {
        Spacer(Modifier.height(12.dp))
        Text(photoText(language, "heading"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = ReferenceInk)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {
                        launcherUnavailable = false
                        val raw = viewModel.cameraOutput()
                        if (raw == null) launcherUnavailable = true else runCatching {
                            raw.toUri().also { pendingCamera = it.toString() }.let { camera.launch(it) }
                        }.onFailure { viewModel.cameraUnavailable(); launcherUnavailable = true }
                    }, enabled = !state.working, colors = ButtonDefaults.buttonColors(containerColor = ReferenceInk), shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 54.dp).testTag("capture_camera")) { Text(photoText(language, "camera")) }
                    OutlinedButton(onClick = {
                        launcherUnavailable = false
                        runCatching { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                            .onFailure { viewModel.cameraUnavailable(); launcherUnavailable = true }
                    }, enabled = !state.working, colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFEAEFFC), contentColor = ReferenceBlue), border = BorderStroke(0.dp, Color.Transparent),
                        shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).heightIn(min = 54.dp).testTag("capture_choose")) { Text(photoText(language, "choose")) }
                }
            OutlinedButton(onClick = { libraryOpen = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("capture_library"),
                shape = RoundedCornerShape(14.dp), border = BorderStroke(0.dp, Color.Transparent), colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFEAEFFC), contentColor = ReferenceBlue)) {
                Text(photoText(language, "library_heading"), fontWeight = FontWeight.Bold)
            }
        }
        if (state.photo == null && !state.working) {
            Surface(Modifier.fillMaxWidth().heightIn(min = 220.dp), color = Color(0xFFEEF1FA), shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFFD1D9F1))) {
                Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    ReferenceIcon("camera", Modifier.size(34.dp))
                    Text(catalog?.label(language, "capture_empty_title") ?: photoText(language, "heading"), Modifier.padding(top = 22.dp), style = MaterialTheme.typography.titleLarge, color = ReferenceBlue)
                    Text(catalog?.label(language, "capture_empty_hint") ?: photoText(language, "intro"), Modifier.padding(top = 14.dp), color = ReferenceMuted)
                    Text(catalog?.label(language, "capture_formats") ?: "JPG · PNG · WebP · BMP", style = MaterialTheme.typography.bodySmall, color = ReferenceMuted)
                }
            }
        }
        if (state.working) Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("capture_working")) {
            CircularProgressIndicator(); Text(photoText(language, "preparing"), modifier = Modifier.padding(top = 10.dp))
        }
        val errorText = when {
            launcherUnavailable -> photoText(language, "unavailable")
            state.error != null -> photoErrorText(language, state.error)
            state.notice == "cancelled" -> photoText(language, "cancelled")
            state.notice == "restored_missing" -> photoText(language, "missing")
            else -> null
        }
        if (errorText != null) Text(errorText, color = if (state.error == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error, modifier = Modifier.testTag("capture_message"))
        state.photo?.let { photo ->
            Card(Modifier.fillMaxWidth().testTag("capture_preview")) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PhotoRegionEditor(photo.image.value, photo.width, photo.height, language, state.region, state.adjustment,
                        state.registrations, state.recognizing, state.ocrResult, state.translating, state.translationResult, catalog,
                        viewModel::recognize, viewModel::cancelRecognition, viewModel::translateConfirmedText, viewModel::cancelTranslation,
                        viewModel::setRegion, viewModel::setAdjustment, viewModel::addRegistration, viewModel::removeRegistration)
                    Text("${photo.width} × ${photo.height} · ${photo.bytes / 1024} KB", style = MaterialTheme.typography.labelMedium)
                    if (!state.currentPhotoSaved) {
                        Text(photoText(language, "temporary"), style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(value = photoName, onValueChange = { photoName = it.take(80) },
                            label = { Text(photoText(language, "photo_name")) }, singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("photo_save_name"))
                        Button(onClick = { viewModel.saveCurrent(photoName.ifBlank { photoText(language, "default_photo_name") }) },
                            enabled = !state.savingPhoto && !state.working, modifier = Modifier.fillMaxWidth().testTag("photo_save")) {
                            Text(if (state.savingPhoto) photoText(language, "saving") else photoText(language, "save_photo"))
                        }
                    } else Text(photoText(language, "photo_saved"), color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("photo_saved"))
                    state.photoStoreError?.let { error ->
                        Text(if (error == com.koni.core.PhotoStoreFailure.STORAGE_FULL) photoText(language, "storage_full") else photoText(language, "save_failed"),
                            color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("photo_save_error"))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !state.working, modifier = Modifier.weight(1f).testTag("capture_replace")) { Text(photoText(language, "replace")) }
                        OutlinedButton(onClick = viewModel::clear, enabled = !state.working, modifier = Modifier.testTag("capture_clear")) { Text(photoText(language, "clear")) }
                    }
                }
            }
        }
        }
        if (libraryOpen) {
        Spacer(Modifier.height(12.dp))
        if (state.savedPhotos.isEmpty()) Text(photoText(language, "library_empty"), modifier = Modifier.testTag("photo_library_empty"))
        state.savedPhotos.forEach { photo ->
            Card(Modifier.fillMaxWidth().testTag("saved_photo_${photo.id.value}")) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(photo.name, style = MaterialTheme.typography.titleMedium)
                    Text("${photo.width} × ${photo.height} · ${photo.bytes / 1024} KB", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.openSaved(photo) }, modifier = Modifier.weight(1f).testTag("photo_open_${photo.id.value}")) { Text(photoText(language, "open_photo")) }
                        OutlinedButton(onClick = { deleteTarget = photo.id }, modifier = Modifier.testTag("photo_delete_${photo.id.value}")) { Text(photoText(language, "delete_photo")) }
                    }
                    OutlinedTextField(value = renameValues[photo.id.value] ?: photo.name,
                        onValueChange = { renameValues[photo.id.value] = it.take(80) }, label = { Text(photoText(language, "photo_name")) },
                        singleLine = true, modifier = Modifier.fillMaxWidth().testTag("photo_rename_${photo.id.value}"))
                    OutlinedButton(onClick = { viewModel.renameSaved(photo.id, renameValues[photo.id.value] ?: photo.name) },
                        modifier = Modifier.testTag("photo_rename_save_${photo.id.value}")) { Text(photoText(language, "rename_photo")) }
                }
            }
        }
        }
    }
    deleteTarget?.let { id ->
        AlertDialog(onDismissRequest = { deleteTarget = null },
            title = { Text(photoText(language, "delete_confirm_title")) },
            text = { Text(photoText(language, "delete_confirm_body")) },
            confirmButton = { Button(onClick = { viewModel.deleteSaved(id); deleteTarget = null }, modifier = Modifier.testTag("photo_delete_confirm")) { Text(photoText(language, "delete_photo")) } },
            dismissButton = { OutlinedButton(onClick = { deleteTarget = null }) { Text(photoText(language, "cancel")) } })
    }
    }
}

private fun photoText(language: AppLanguage, key: String): String {
    val rows = mapOf(
        "heading" to listOf("직접 찍어서 읽어 보세요", "Read a sign from a photo", "写真を撮って読んでみましょう", "拍照识别文字", "拍照辨識文字", "Chụp ảnh để đọc biển hiệu"),
        "intro" to listOf("간판 사진을 찍거나 기기에서 선택해 글자 읽기를 준비해요.", "Take a sign photo or choose one from your device to prepare it for reading.", "看板を撮影するか、端末から選んで読み取りの準備をします。", "拍摄或从设备选择招牌照片，准备识别文字。", "拍攝或從裝置選擇招牌照片，準備辨識文字。", "Chụp hoặc chọn ảnh biển hiệu để chuẩn bị đọc chữ."),
        "privacy" to listOf("촬영 사진은 자동 저장되고, 기기에서 고른 사진은 저장 버튼을 눌러야 보관돼요. 사진은 이 기기 안에만 저장됩니다.", "Camera photos save automatically. Photos you pick are saved only after you tap Save. Photos stay on this device.", "撮影した写真は自動保存され、選んだ写真は保存ボタンを押すと保存されます。写真は端末内にのみ保存されます。", "拍摄的照片会自动保存；从设备选择的照片需点按保存。照片仅保存在本机。", "拍攝的照片會自動儲存；從裝置選擇的照片需點選儲存。照片僅儲存在本機。", "Ảnh chụp được lưu tự động. Ảnh chọn từ thiết bị chỉ lưu khi bạn nhấn Lưu. Ảnh chỉ lưu trên thiết bị này."),
        "camera" to listOf("사진 촬영", "Take photo", "写真を撮る", "拍照", "拍照", "Chụp ảnh"),
        "choose" to listOf("사진 선택", "Choose photo", "写真を選ぶ", "选择照片", "選擇照片", "Chọn ảnh"),
        "preparing" to listOf("사진을 확인하고 있어요…", "Checking photo…", "写真を確認しています…", "正在检查照片…", "正在檢查照片…", "Đang kiểm tra ảnh…"),
        "temporary" to listOf("임시 미리보기예요. 사진 보관함에 저장되지는 않아요.", "This is a temporary preview. It is not saved to your photo library.", "一時プレビューです。写真ライブラリには保存されません。", "这是临时预览，不会保存到照片库。", "這是暫存預覽，不會儲存到相片庫。", "Đây là bản xem trước tạm thời, chưa được lưu vào thư viện ảnh."),
        "replace" to listOf("다른 사진", "Replace", "別の写真", "更换照片", "更換照片", "Đổi ảnh"),
        "clear" to listOf("사진 닫기", "Close photo", "写真を閉じる", "关闭照片", "關閉相片", "Đóng ảnh"),
        "preview_description" to listOf("선택한 간판 사진", "Selected sign photo", "選択した看板写真", "已选招牌照片", "已選招牌照片", "Ảnh biển hiệu đã chọn"),
        "preview_error" to listOf("미리보기를 열 수 없어요.", "Could not open the preview.", "プレビューを開けません。", "无法打开预览。", "無法開啟預覽。", "Không thể mở bản xem trước."),
        "cancelled" to listOf("취소했어요. 기존 사진은 그대로예요.", "Cancelled. Your previous photo is unchanged.", "キャンセルしました。前の写真はそのままです。", "已取消，原照片保持不变。", "已取消，原照片保持不變。", "Đã hủy. Ảnh trước vẫn được giữ nguyên."),
        "unavailable" to listOf("카메라나 사진 선택을 열 수 없어요. 기기에서 다시 시도해 주세요.", "Camera or photo picker is unavailable. Try again on this device.", "カメラまたは写真選択を開けません。端末でもう一度お試しください。", "无法打开相机或照片选择器，请在设备上重试。", "無法開啟相機或照片選擇器，請在裝置上重試。", "Không mở được máy ảnh hoặc trình chọn ảnh. Vui lòng thử lại."),
        "missing" to listOf("임시 사진이 사라졌어요. 다시 선택해 주세요.", "The temporary photo is no longer available. Please choose it again.", "一時写真が見つかりません。もう一度選択してください。", "临时照片已不存在，请重新选择。", "暫存照片已不存在，請重新選擇。", "Ảnh tạm không còn. Vui lòng chọn lại."),
        "photo_name" to listOf("사진 이름", "Photo name", "写真の名前", "照片名称", "相片名稱", "Tên ảnh"),
        "default_photo_name" to listOf("간판 사진", "Sign photo", "看板写真", "招牌照片", "招牌照片", "Ảnh biển hiệu"),
        "saving" to listOf("저장 중…", "Saving…", "保存中…", "正在保存…", "正在儲存…", "Đang lưu…"),
        "save_photo" to listOf("사진 저장", "Save photo", "写真を保存", "保存照片", "儲存相片", "Lưu ảnh"),
        "photo_saved" to listOf("사진을 이 기기의 보관함에 저장했어요.", "Photo saved to this device.", "写真をこの端末に保存しました。", "照片已保存到此设备。", "相片已儲存至此裝置。", "Đã lưu ảnh vào thiết bị này."),
        "save_failed" to listOf("사진을 저장하지 못했어요. 여유 공간을 확인하고 다시 시도해 주세요.", "Could not save the photo. Check device storage and try again.", "写真を保存できませんでした。空き容量を確認して再試行してください。", "无法保存照片。请检查设备空间后重试。", "無法儲存相片。請確認裝置空間後再試。", "Không thể lưu ảnh. Hãy kiểm tra dung lượng thiết bị rồi thử lại."),
        "storage_full" to listOf("기기 저장 공간이 부족해요. 공간을 확보한 뒤 다시 저장해 주세요.", "Device storage is full. Free up space, then try again.", "端末の空き容量が不足しています。空き容量を増やしてから再試行してください。", "设备存储空间不足。请腾出空间后重试。", "裝置儲存空間不足。請釋出空間後再試。", "Thiết bị không đủ dung lượng. Hãy giải phóng dung lượng rồi thử lại."),
        "library_heading" to listOf("사진 보관함", "Photo library", "写真ライブラリ", "照片库", "相片庫", "Thư viện ảnh"),
        "library_empty" to listOf("저장한 사진이 없어요.", "No saved photos yet.", "保存した写真はありません。", "还没有保存的照片。", "尚未儲存相片。", "Chưa có ảnh nào được lưu."),
        "open_photo" to listOf("열기", "Open", "開く", "打开", "開啟", "Mở"),
        "delete_photo" to listOf("삭제", "Delete", "削除", "删除", "刪除", "Xóa"),
        "rename_photo" to listOf("이름 저장", "Save name", "名前を保存", "保存名称", "儲存名稱", "Lưu tên"),
        "delete_confirm_title" to listOf("사진을 삭제할까요?", "Delete this photo?", "写真を削除しますか？", "要删除这张照片吗？", "要刪除這張相片嗎？", "Xóa ảnh này?"),
        "delete_confirm_body" to listOf("이 사진만 이 기기의 보관함에서 삭제됩니다.", "Only this photo will be removed from this device.", "この端末からこの写真のみ削除されます。", "仅从此设备删除这张照片。", "只會從此裝置刪除這張相片。", "Chỉ ảnh này bị xóa khỏi thiết bị."),
        "cancel" to listOf("취소", "Cancel", "キャンセル", "取消", "取消", "Hủy"),
    )
    return rows.getValue(key)[language.ordinal]
}

private fun photoErrorText(language: AppLanguage, failure: PhotoInputFailure): String {
    val key = when (failure) {
        PhotoInputFailure.SOURCE_UNAVAILABLE -> listOf("사진에 접근할 수 없어요. 다시 선택해 주세요.", "Photo unavailable. Please choose it again.", "写真にアクセスできません。もう一度選択してください。", "无法访问照片，请重新选择。", "無法存取照片，請重新選擇。", "Không thể truy cập ảnh. Vui lòng chọn lại.")
        PhotoInputFailure.UNSUPPORTED_FORMAT -> listOf("JPEG, PNG, WEBP 사진만 사용할 수 있어요.", "Use a JPEG, PNG, or WEBP image.", "JPEG、PNG、WEBP画像を選択してください。", "请选择 JPEG、PNG 或 WEBP 图片。", "請選擇 JPEG、PNG 或 WEBP 圖片。", "Hãy chọn ảnh JPEG, PNG hoặc WEBP.")
        PhotoInputFailure.TOO_LARGE -> listOf("12MB 이하 사진을 선택해 주세요.", "Choose a photo no larger than 12 MB.", "12MB以下の写真を選択してください。", "请选择不超过 12MB 的照片。", "請選擇不超過 12MB 的照片。", "Hãy chọn ảnh không quá 12 MB.")
        PhotoInputFailure.TOO_MANY_PIXELS -> listOf("사진 해상도가 너무 커요. 더 작은 사진을 선택해 주세요.", "Photo resolution is too large. Choose a smaller image.", "画像の解像度が大きすぎます。小さい画像を選択してください。", "照片分辨率过大，请选择较小的照片。", "照片解析度過大，請選擇較小的照片。", "Độ phân giải ảnh quá lớn. Hãy chọn ảnh nhỏ hơn.")
        PhotoInputFailure.INVALID_IMAGE -> listOf("이미지 파일을 읽을 수 없어요. 다른 사진을 선택해 주세요.", "This image could not be read. Choose another photo.", "画像を読み込めません。別の写真を選択してください。", "无法读取此图片，请选择其他照片。", "無法讀取此圖片，請選擇其他照片。", "Không đọc được ảnh này. Hãy chọn ảnh khác.")
        PhotoInputFailure.PREPARATION_FAILED -> listOf("사진 준비에 실패했어요. 다시 시도해 주세요.", "Could not prepare the photo. Please try again.", "写真を準備できませんでした。もう一度お試しください。", "照片准备失败，请重试。", "照片準備失敗，請重試。", "Không thể chuẩn bị ảnh. Vui lòng thử lại.")
    }
    return key[language.ordinal]
}
