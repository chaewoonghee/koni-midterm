package com.koni.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koni.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun TravelNotebookScreen(vm: TravelNotebookViewModel, home: HomeViewModel, homeState: HomeUiState, onJournal: (String) -> Unit = {}, onRestaurantGuide: (Sign) -> Unit = {}, onHome: (() -> Unit)? = null) {
    val state by vm.state.collectAsStateWithLifecycle()
    val language = homeState.snapshot?.language ?: AppLanguage.EN
    val catalog = homeState.snapshot?.catalog
    var visitedTab by remember { mutableStateOf(false) }
    val copy = notebookCopy(language)
    Column(Modifier.fillMaxSize().testTag("screen_NOTEBOOK")) {
        ReferenceHeader(catalog?.label(language, "saved") ?: copy.title, onHome)
        Column(Modifier.padding(horizontal = 16.dp).weight(1f)) {
        Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(10.dp))
        Text(catalog?.label(language, "travel_moments") ?: copy.title, style = MaterialTheme.typography.titleLarge, color = ReferenceInk)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().background(Color(0xFFEEF1F9), RoundedCornerShape(17.dp)).padding(5.dp)) {
            listOf(false, true).forEach { visited ->
                Surface(Modifier.weight(1f).selectable(selected = visitedTab == visited, role = Role.Tab, onClick = { visitedTab = visited })
                    .testTag(if (visited) "notebook_visited_tab" else "notebook_want_tab"),
                    color = if (visitedTab == visited) Color.White else Color.Transparent, shape = RoundedCornerShape(13.dp)) {
                    Text((if (visited) copy.visited else copy.want) + " " + state.places.count { it.visited == visited }, Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = if (visitedTab == visited) ReferenceBlue else ReferenceMuted,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                }
            }
        }
        }
        if (state.error) Text(copy.error, color = MaterialTheme.colorScheme.error)
        val rows = state.places.filter { it.visited == visitedTab }
        if (state.loading) CircularProgressIndicator()
        else if (rows.isEmpty()) {
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 36.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center) {
                ReferenceIcon("heart", Modifier.size(38.dp))
                Spacer(Modifier.height(22.dp))
                Text(catalog?.label(language, if (visitedTab) "visited_empty" else "want_empty") ?: copy.empty(visitedTab), style = MaterialTheme.typography.titleLarge,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = ReferenceInk)
                Text(catalog?.label(language, if (visitedTab) "visited_empty_hint" else "want_empty_hint") ?: copy.hint(visitedTab), Modifier.padding(top = 14.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = ReferenceMuted)
            }
        } else LazyColumn(Modifier.weight(1f).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(rows, key = { it.placeId }) { row ->
                val sign = catalog?.signs?.firstOrNull { it.id == row.signId }
                ElevatedCard(Modifier.fillMaxWidth().testTag("notebook_${row.placeId}")) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (sign != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            NotebookPhoto(home, sign.imagePath)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(sign.ko, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(sign.localized(language).meaning, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val related = catalog?.signs?.filter { it.imagePath == sign.imagePath && it.id != sign.id }.orEmpty()
                            if (related.isNotEmpty()) Text(related.joinToString(" · ") { it.ko }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (sign.phrase.isNotBlank()) Text(sign.phrase, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            }
                        } else Text(row.signId)
                        NotebookActions(if (visitedTab) copy.moveWant else copy.markVisited, copy.journal, copy.remove,
                            row.placeId, { vm.visit(row.placeId, !visitedTab) }, { onJournal(row.placeId) }, { vm.remove(row.placeId) },
                            guideLabel = if (sign != null && RestaurantGuideRules.isAvailable(sign)) catalog.label(language, "restaurant_say") else null,
                            onGuide = { if (sign != null) onRestaurantGuide(sign) })
                    }
                }
            }
            item {
                Text(listOf(
                            "목록에서 삭제해도 공개 후기와 나의 메모는 유지돼요.",
                            "Removing a place from this list keeps your public review and private note.",
                            "一覧から削除しても、公開レビューと自分のメモは保持されます。",
                            "从列表移除地点后，您的公开评价和私人笔记仍会保留。",
                            "從清單移除地點後，您的公開評論和私人筆記仍會保留。",
                            "Xóa địa điểm khỏi danh sách vẫn giữ đánh giá công khai và ghi chú riêng của bạn."
                        )[language.ordinal], Modifier.padding(horizontal = 4.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = ReferenceMuted)
            }
        }
        }
        if (onHome != null) ReferencePrimary(catalog?.label(language, "home_back") ?: copy.title, Modifier.padding(horizontal = 22.dp, vertical = 12.dp)) { onHome() }
    }
}

@Composable internal fun NotebookActions(visit: String, journal: String, remove: String, id: String,
    onVisit: () -> Unit, onJournal: () -> Unit, onRemove: () -> Unit,
    guideLabel: String? = null, onGuide: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onVisit, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = PaddingValues(8.dp)) { Text(visit, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            OutlinedButton(onClick = onJournal, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_journal_$id"), contentPadding = PaddingValues(8.dp)) { Text(journal, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (guideLabel != null) OutlinedButton(onClick = onGuide,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("notebook_restaurant_guide_$id"), contentPadding = PaddingValues(8.dp)) {
                Text(guideLabel, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            } else Spacer(Modifier.weight(1f))
            TextButton(onClick = onRemove, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("notebook_remove_$id")) { Text(remove) }
        }
    }
}

@Composable private fun NotebookPhoto(home: HomeViewModel, path: String) {
    var bitmap by remember(path) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(path) { bitmap = withContext(Dispatchers.IO) { runCatching { home.image(path).let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) } }.getOrNull() } }
    Box(Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEEF1F9)), contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize()) }
    }
}

private data class NotebookCopy(val title:String,val note:String,val want:String,val visited:String,val error:String,val remove:String,val markVisited:String,val moveWant:String,val journal:String,val empty:(Boolean)->String,val hint:(Boolean)->String)
private fun notebookCopy(l: AppLanguage): NotebookCopy {
    val all = listOf(
        NotebookCopy("여행 수첩","간판 사진 기준의 목록이에요. 주변 검색 결과는 사진 속 실제 지점과 다를 수 있어요.","가볼 곳","다녀온 곳","저장에 실패했어요. 다시 열어 주세요.","삭제","다녀온 곳으로 이동","가볼 곳으로 이동","후기·메모",{"아직 다녀온 곳이 없어요"},{"학습 카드에서 장소를 저장하거나 방문 상태를 바꿀 수 있어요"}),
        NotebookCopy("Travel notebook","Places are grouped by lesson-sign photo; nearby results may be a different location.","Want to visit","Visited","Could not save. Reopen this screen to retry.","Remove","Mark visited","Move to want to visit","Review · memo",{"No places visited yet"},{"Save a place from a study card or change its visit status"}),
        NotebookCopy("旅行ノート","学習用の看板写真ごとにまとめています。周辺検索の場所と写真の店舗は異なる場合があります。","行きたい","訪問済み","保存できませんでした。画面を開き直してください。","削除","訪問済みにする","行きたい場所へ戻す","レビュー・メモ",{"訪問した場所はまだありません"},{"学習カードから保存するか、訪問状況を変更できます"}),
        NotebookCopy("旅行手册","按学习招牌照片归类；附近搜索结果可能不是照片中的店铺。","想去","去过","保存失败，请重新打开页面。","删除","标记为去过","移回想去","评价·备注",{"还没有去过的地方"},{"可从学习卡片收藏地点或更改到访状态"}),
        NotebookCopy("旅行手冊","依學習招牌照片分類；附近搜尋結果可能是不同店家。","想去","去過","儲存失敗，請重新開啟頁面。","刪除","標記為去過","移回想去","評價·備註",{"還沒有去過的地方"},{"可從學習卡片收藏地點或更改到訪狀態"}),
        NotebookCopy("Sổ tay du lịch","Địa điểm được nhóm theo ảnh biển hiệu; kết quả gần đó có thể là nơi khác.","Muốn đến","Đã ghé","Không lưu được. Hãy mở lại màn hình.","Xóa","Đánh dấu đã ghé","Chuyển về muốn đến","Đánh giá · ghi chú",{"Bạn chưa ghé thăm nơi nào"},{"Lưu địa điểm từ thẻ học hoặc đổi trạng thái ghé thăm"}),
    )
    return all[l.ordinal]
}
