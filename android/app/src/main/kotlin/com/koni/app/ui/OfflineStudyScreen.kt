package com.koni.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koni.core.*
import kotlinx.coroutines.launch

@Composable
fun OfflineStudyScreen(viewModel: OfflineStudyViewModel, catalog: SignCatalog?, language: AppLanguage, learning: LearningSnapshot) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableStateOf(OfflineStudyScope.ALL.name) }
    var choosingDocument by rememberSaveable { mutableStateOf(false) }
    val selection = OfflineStudyScope.valueOf(selected)
    val available = catalog?.let { data -> when (selection) {
        OfflineStudyScope.ALL -> data.signs.size
        OfflineStudyScope.FOOD -> data.select(SignScope.FOOD).size
        OfflineStudyScope.SHOPS -> data.select(SignScope.SHOPS).size
        OfflineStudyScope.TRANSPORT -> data.select(SignScope.TRANSPORT).size
        OfflineStudyScope.PLACES -> data.select(SignScope.PLACES).size
        OfflineStudyScope.NOTICES -> data.select(SignScope.NOTICES).size
        OfflineStudyScope.LAST_REVIEW -> data.signs.count { learning.progress[it.id]?.last == Rating.REVIEW_AGAIN }
    } } ?: 0
    val label: (String) -> String = { key -> catalog?.label(language, key) ?: key }
    val choices = listOf(
        OfflineStudyScope.ALL to label("all_signs"), OfflineStudyScope.FOOD to label("food"),
        OfflineStudyScope.SHOPS to label("shops"), OfflineStudyScope.TRANSPORT to label("transport"),
        OfflineStudyScope.PLACES to label("places"), OfflineStudyScope.NOTICES to label("notices"),
        OfflineStudyScope.LAST_REVIEW to label("offline_review"),
    )
    var expanded by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri -> choosingDocument = false; viewModel.save(uri?.toString()) }
    val savedText = listOf("파일을 저장했어요. 다운로드한 HTML을 브라우저로 열어 주세요.", "File saved. Open the downloaded HTML in a browser.", "ファイルを保存しました。ダウンロードしたHTMLをブラウザーで開いてください。", "文件已保存。请在浏览器中打开下载的 HTML。", "檔案已儲存。請在瀏覽器中開啟下載的 HTML。", "Đã lưu tệp. Hãy mở HTML đã tải bằng trình duyệt.")[language.ordinal]
    val failedText = listOf("파일을 만들거나 저장하지 못했어요. 공간을 확인하고 다시 시도해 주세요.", "Could not create or save the file. Check storage and try again.", "ファイルを作成・保存できませんでした。空き容量を確認して再試行してください。", "无法创建或保存文件。请检查存储空间后重试。", "無法建立或儲存檔案。請確認儲存空間後重試。", "Không thể tạo hoặc lưu tệp. Hãy kiểm tra dung lượng rồi thử lại.")[language.ordinal]
    val emptyText = listOf("다시 복습할 간판이 없어요.", "There are no signs to review again.", "もう一度復習する看板はありません。", "没有需要再次复习的招牌。", "沒有需要再次複習的招牌。", "Không có biển hiệu cần ôn lại.")[language.ordinal]
    val prepareText = listOf("복습 파일 준비", "Prepare review file", "復習ファイルを準備", "准备复习文件", "準備複習檔案", "Chuẩn bị tệp ôn tập")[language.ordinal]
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label("offline_title1") + " " + label("offline_title2"), style = MaterialTheme.typography.titleLarge)
        Text(label("offline_description"), style = MaterialTheme.typography.bodyMedium)
        Text(label("offline_step1"), style = MaterialTheme.typography.bodySmall)
        Text(label("offline_step2"), style = MaterialTheme.typography.bodySmall)
        Text(label("offline_step3"), style = MaterialTheme.typography.bodySmall)
        Text(label("offline_warning"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        Box {
            OutlinedButton(onClick = { expanded = true }, enabled = !state.working, modifier = Modifier.fillMaxWidth().testTag("offline_scope")) {
                Text("${choices.first { it.first == selection }.second} · $available")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                choices.forEach { (value, text) -> DropdownMenuItem(text = { Text(text) }, onClick = { selected = value.name; expanded = false; viewModel.cancel() }, modifier = Modifier.testTag("offline_scope_${value.name}")) }
            }
        }
        Button(onClick = { val c = catalog ?: return@Button; scope.launch { viewModel.prepare(c, language, learning, selection) } }, enabled = !state.working && available > 0,
            modifier = Modifier.fillMaxWidth().testTag("offline_prepare")) { Text(if (state.working)
                listOf("파일을 준비하고 있어요…", "Preparing your file…", "ファイルを準備しています…", "正在准备文件…", "正在準備檔案…", "Đang chuẩn bị tệp…")[language.ordinal]
                else prepareText) }
        if (state.ready) {
            Text("${state.cards} · ${"%.1f".format(java.util.Locale.ROOT, state.bytes / 1_048_576.0)} MB", modifier = Modifier.testTag("offline_pack_size"))
            Button(enabled = !choosingDocument && !state.working, onClick = { state.filename?.let { choosingDocument = true; picker.launch(it) } }, modifier = Modifier.fillMaxWidth().testTag("offline_save")) { Text(label("offline_download")) }
        }
        if (state.saved) Text(savedText, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("offline_saved"))
        if (state.error == "empty") Text(emptyText, color = MaterialTheme.colorScheme.error)
        if (state.error == "build" || state.error == "save") Text(failedText, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("offline_error"))
        Text(label("offline_limit"), style = MaterialTheme.typography.bodySmall)
    }
}
