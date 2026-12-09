package com.koni.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.koni.core.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun words(language: AppLanguage, vararg items: List<String>) = items.map { it[language.ordinal] }
private val languages = listOf("한국어", "English", "日本語", "简体中文", "繁體中文", "Tiếng Việt")

@Composable
fun MoreScreen(learning: LearningViewModel, learningState: LearningUiState, language: AppLanguage,
    onOffline: () -> Unit, onSettings: () -> Unit, onHome: (() -> Unit)? = null) {
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }
    var resetBusy by remember { mutableStateOf(false) }
    var resetFailed by remember { mutableStateOf(false) }
    val text = words(language,
        listOf("더보기", "More", "その他", "更多", "更多", "Thêm"),
        listOf("학습과 설정", "Learning & settings", "学習と設定", "学习与设置", "學習與設定", "Học tập và cài đặt"),
        listOf("오프라인 학습", "Offline study", "オフライン学習", "离线学习", "離線學習", "Học ngoại tuyến"),
        listOf("설정", "Settings", "設定", "设置", "設定", "Cài đặt"),
        listOf("학습 기록 초기화", "Reset learning", "学習記録をリセット", "重置学习记录", "重設學習記錄", "Đặt lại dữ liệu học"),
        listOf("초기화할까요? 학습·퀴즈 기록만 초기화돼요. 사진·수첩·후기·메모, 언어 설정, 버튼 배치와 다섯 메뉴는 유지됩니다.", "Reset learning and quiz history only? Photos, notebook, reviews, notes, language, button layout, and all five tabs will remain.", "学習・クイズの記録だけをリセットしますか？写真・手帳・レビュー・メモ・言語設定・ボタン配置と5つのメニューは保持されます。", "只重置学习和测验记录吗？照片、旅行本、评价、笔记、语言设置、按钮布局及五个菜单都会保留。", "只重設學習和測驗記錄嗎？相片、旅遊手冊、評論、筆記、語言設定、按鈕配置及五個選單都會保留。", "Chỉ đặt lại lịch sử học và câu đố? Ảnh, sổ tay, đánh giá, ghi chú, ngôn ngữ, bố cục nút và năm mục điều hướng vẫn được giữ."),
        listOf("취소", "Cancel", "キャンセル", "取消", "取消", "Hủy"),
        listOf("확인", "Reset", "初期化", "重置", "重設", "Đặt lại"),
        listOf("초기화에 실패했어요. 다시 시도해 주세요.", "Reset failed. Please try again.", "初期化に失敗しました。もう一度お試しください。", "重置失败，请重试。", "重設失敗，請重試。", "Đặt lại thất bại. Hãy thử lại."))
    Column(Modifier.fillMaxSize().testTag("screen_MORE")) {
        ReferenceHeader(text[0], onHome)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(text[1], style = MaterialTheme.typography.headlineMedium, color = ReferenceInk)
            Spacer(Modifier.height(12.dp))
            listOf(text[2] to onOffline, text[3] to onSettings, text[4] to { confirmReset = true; resetFailed = false }).forEachIndexed { index, item ->
                OutlinedCard(onClick = item.second, modifier = Modifier.fillMaxWidth().testTag("more_item_$index"), shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, ReferenceLine), colors = CardDefaults.outlinedCardColors(containerColor = Color.White)) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        val tones = listOf(Color(0xFFEEF1FF), Color(0xFFE9F3ED), Color(0xFFF2EDFA), Color(0xFFEEF1FF))
                        Surface(shape = RoundedCornerShape(15.dp), color = tones[index + 1], modifier = Modifier.size(46.dp)) {
                            Box(contentAlignment = Alignment.Center) { ReferenceIcon(listOf("book", "settings", "reset")[index], Modifier.size(24.dp), if (index == 0) Color(0xFF548A78) else ReferenceBlue) }
                        }
                        Text(item.first, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Text("→", color = ReferenceMuted)
                    }
                }
            }
        }
    }
    if (confirmReset) AlertDialog(onDismissRequest = { if (!resetBusy) confirmReset = false },
        title = { Text(text[4]) }, text = { Text(text[5]) },
        confirmButton = { Button(enabled = !resetBusy && !learningState.saving, onClick = { resetBusy = true; resetFailed = false; scope.launch {
            val done = learning.resetLearning()
            withContext(Dispatchers.Main.immediate) {
                resetBusy = false
                if (done) confirmReset = false else resetFailed = true
            }
        } }, modifier = Modifier.testTag("more_reset_confirm")) { Text(text[7]) } },
        dismissButton = { TextButton(enabled = !resetBusy, onClick = { confirmReset = false }, modifier = Modifier.testTag("more_reset_cancel")) { Text(text[6]) } })
    if (resetFailed) Text(text[8], color = MaterialTheme.colorScheme.error)
}

@Composable
fun MoreDetail(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack, modifier = Modifier.testTag("more_detail_back")) { Text("‹  $title") }
        content()
    }
}

@Composable
fun SettingsScreen(home: HomeViewModel, homeState: HomeUiState, learning: LearningViewModel, learningState: LearningUiState,
    onBack: () -> Unit = {}) {
    val language = homeState.snapshot?.language ?: AppLanguage.EN
    val t = words(language,
        listOf("설정", "Settings", "設定", "设置", "設定", "Cài đặt"),
        listOf("화면 언어", "Interface language", "表示言語", "界面语言", "介面語言", "Ngôn ngữ giao diện"),
        listOf("학습 버튼 위치", "Learning button layout", "学習ボタンの配置", "学习按钮位置", "學習按鈕位置", "Vị trí nút học"),
        listOf("왼쪽 다시 복습 · 오른쪽 알고 있어요", "Review left · I know it right", "左：もう一度 · 右：知っている", "左侧：再复习 · 右侧：我知道", "左側：再複習 · 右側：我知道", "Ôn lại trái · Đã biết phải"),
        listOf("왼쪽 알고 있어요 · 오른쪽 다시 복습", "I know it left · Review right", "左：知っている · 右：もう一度", "左侧：我知道 · 右侧：再复习", "左側：我知道 · 右側：再複習", "Đã biết trái · Ôn lại phải"),
        listOf("스와이프 방향도 버튼 배치와 함께 바뀝니다.", "Swipe direction follows the button layout.", "スワイプ方向もボタン配置に合わせて変わります。", "滑动方向也会随按钮位置变化。", "滑動方向也會隨按鈕位置改變。", "Hướng vuốt đổi theo vị trí nút."))
    val scope = rememberCoroutineScope()
    var languageMenu by remember { mutableStateOf(false) }
    val selected = learningState.stored?.ratingLayout ?: RatingLayout.REVIEW_LEFT
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 16.dp)) {
        item { TextButton(onClick = onBack, modifier = Modifier.testTag("settings_back")) {
            Text("‹  " + (homeState.snapshot?.catalog?.label(language, "back") ?: t[0]))
        } }
        item { Text(t[0], style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item { ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) {
            Text(t[1], style = MaterialTheme.typography.titleMedium)
            Box { OutlinedButton(onClick = { languageMenu = true }, modifier = Modifier.fillMaxWidth().testTag("settings_language")) { Text(languages[language.ordinal]) }
                DropdownMenu(expanded = languageMenu, onDismissRequest = { languageMenu = false }) { AppLanguage.entries.forEach { choice -> DropdownMenuItem(text = { Text(languages[choice.ordinal]) }, onClick = { languageMenu = false; scope.launch { home.changeLanguage(choice) } }, modifier = Modifier.testTag("settings_language_${choice.code}")) } }
            }
        } } }
        item { ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) {
            Text(t[2], style = MaterialTheme.typography.titleMedium)
            val catalog = homeState.snapshot?.catalog
            listOf(RatingLayout.REVIEW_LEFT to (catalog?.label(language, "rating_standard") ?: t[3]),
                RatingLayout.KNOWN_LEFT to (catalog?.label(language, "rating_reversed") ?: t[4])).forEach { (layout, label) ->
                Row(Modifier.fillMaxWidth().selectable(selected = selected == layout,
                    onClick = { learning.setRatingLayout(layout) }, role = Role.RadioButton)
                    .testTag("settings_layout_${layout.name}")) {
                    RadioButton(selected == layout, onClick = null)
                    Text(label, Modifier.padding(top = 12.dp))
                }
            }
            Text(t[5], style = MaterialTheme.typography.bodySmall)
        } } }
    }
}

@Composable
fun PhotoSourcesScreen(catalog: SignCatalog?, language: AppLanguage) {
    val title = listOf("사진 출처", "Photo sources", "写真の出典", "照片来源", "相片來源", "Nguồn ảnh")[language.ordinal]
    val real = listOf("실제 촬영 사진", "Photograph", "実際の写真", "实拍照片", "實拍相片", "Ảnh chụp thật")[language.ordinal]
    val generated = listOf("AI 생성 학습 예시", "AI-generated learning example", "AI生成の学習例", "AI生成的学习示例", "AI 生成的學習範例", "Ví dụ học tập do AI tạo")[language.ordinal]
    val noSource = listOf("출처 정보 없음", "Source details unavailable", "出典情報なし", "暂无来源信息", "沒有來源資訊", "Không có thông tin nguồn")[language.ordinal]
    val creditLabel = listOf("촬영·출처", "Credit and source", "撮影者・出典", "作者与来源", "作者與來源", "Tác giả và nguồn")[language.ordinal]
    val licenseLabel = listOf("라이선스", "License", "ライセンス", "许可", "授權", "Giấy phép")[language.ordinal]
    val uri = LocalUriHandler.current
    val signs = catalog?.signs.orEmpty()
    LazyColumn(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item { Text("${signs.size} · " + listOf("간판의 사진 출처·라이선스 및 생성 예시 정보", "photo credits, licenses, and generated examples", "写真の出典・ライセンスと生成例", "照片来源、许可和生成示例", "相片來源、授權和生成範例", "nguồn ảnh, giấy phép và ví dụ tạo sinh")[language.ordinal]) }
        items(signs.size, key = { signs[it].id }) { i ->
            val sign = signs[i]
            ElevatedCard(Modifier.fillMaxWidth().testTag("photo_source_${sign.id}")) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(sign.localized(language).meaning.ifBlank { sign.ko }, style = MaterialTheme.typography.titleSmall)
                if (sign.generated) {
                    Text(generated, style = MaterialTheme.typography.labelMedium)
                    Text(generatedPhotoDescription(sign, language), style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(real, style = MaterialTheme.typography.labelMedium)
                    Text("$creditLabel: ${sign.photoCredit.ifBlank { noSource }}", style = MaterialTheme.typography.bodySmall)
                    if (sign.photoSource.isNotBlank()) TextButton(onClick = { runCatching { uri.openUri(sign.photoSource) } }) { Text("${listOf("원본 보기", "View source", "出典を開く", "查看来源", "查看來源", "Xem nguồn")[language.ordinal]} · ${sign.photoSource}") }
                    if (sign.photoLicenseUrl.isNotBlank()) TextButton(onClick = { runCatching { uri.openUri(sign.photoLicenseUrl) } }) { Text("$licenseLabel · ${sign.photoLicenseUrl}") }
                }
            } }
        }
    }
}
