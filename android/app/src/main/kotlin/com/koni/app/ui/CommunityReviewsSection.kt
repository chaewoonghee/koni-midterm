package com.koni.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koni.core.AppLanguage
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CommunityReviewsSection(vm: CommunityReviewsViewModel, language: AppLanguage) {
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmation by remember(state.subject) { mutableStateOf<String?>(null) }
    fun text(key: String) = communityText(language, key)
    Text(text("title"), style = MaterialTheme.typography.titleLarge)
    Text(text(if (state.subject?.kind == "place") "place" else "expression"), style = MaterialTheme.typography.bodyMedium)
    if (!state.configured) {
        Text(text("not_configured"), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("community_not_configured"))
        return
    }
    val busy = state.saving || state.loading
    Text(text("write"), style = MaterialTheme.typography.titleMedium)
    Text(text(if (state.subject?.kind == "place") "satisfaction" else "usefulness"), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..5).forEach { value -> FilterChip(selected = state.rating == value, enabled = !busy,
            onClick = { vm.rating(value) }, label = { Text("$value ★") }) }
    }
    OutlinedTextField(value = state.draft, onValueChange = vm::draft, enabled = !state.saving,
        modifier = Modifier.fillMaxWidth().testTag("community_draft"), minLines = 3, maxLines = 7,
        label = { Text(text("draft")) }, supportingText = { Text("${state.draft.trim().length} / 500") })
    Button(onClick = { confirmation = "publish" }, enabled = !busy && state.draft.trim().length in 5..500,
        modifier = Modifier.fillMaxWidth().testTag("community_publish")) { Text(text("publish")) }
    if (state.mine != null) OutlinedButton(onClick = { confirmation = "remove" }, enabled = !busy,
        modifier = Modifier.fillMaxWidth().testTag("community_delete")) { Text(text("remove")) }
    Text(text("ownership"), style = MaterialTheme.typography.bodySmall)
    state.error?.let { Text(text(if (it in setOf("moderated", "rate_limited")) it else "error"), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("community_error")) }
    state.notice?.let { Text(text(it), color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("community_notice")) }
    HorizontalDivider()
    OutlinedButton(onClick = { vm.refresh() }, enabled = !busy, modifier = Modifier.testTag("community_refresh")) { Text(text("refresh")) }
    if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (!state.loading && state.error == null && state.reviews.isEmpty()) Text(text("empty"))
    state.reviews.forEach { review ->
        OutlinedCard(Modifier.fillMaxWidth().testTag("community_review_${review.id}")) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${review.author} · ${review.rating} ★", style = MaterialTheme.typography.titleSmall)
                Text(review.text, style = MaterialTheme.typography.bodyLarge)
                Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.forLanguageTag(language.code)).format(Date(review.updatedAt)),
                    style = MaterialTheme.typography.bodySmall)
                if (!review.mine) TextButton(onClick = { confirmation = "report:${review.id}" }, enabled = !busy) { Text(text("report")) }
            }
        }
    }
    if (state.cursor != null) OutlinedButton(onClick = { vm.refresh(more = true) }, enabled = !busy) { Text(text("more")) }
    confirmation?.let { action ->
        val key = when { action == "publish" -> "confirm_public"; action == "remove" -> "confirm_remove"; else -> "confirm_report" }
        AlertDialog(onDismissRequest = { confirmation = null }, title = { Text(text(key)) },
            text = { Text(text(if (action == "publish") "public_notice" else key)) },
            confirmButton = { TextButton(onClick = {
                confirmation = null
                when { action == "publish" -> vm.publish(language); action == "remove" -> vm.remove(); else -> vm.report(action.substringAfter(':')) }
            }) { Text(text("confirm")) } },
            dismissButton = { TextButton(onClick = { confirmation = null }) { Text(text("cancel")) } })
    }
}

internal fun communityText(language: AppLanguage, key: String): String = (when (key) {
    "title" -> listOf("함께 나누는 후기", "Community reviews", "みんなのレビュー", "大家的评价", "大家的評論", "Chia sẻ trải nghiệm")
    "expression" -> listOf("이 표현을 본 경험이나 학습 팁을 다른 학습자와 나눠 보세요. 특정 매장에 대한 후기가 아니에요.", "Share where you've seen this expression or a useful learning tip. These reviews are about the expression, not a specific shop.", "この表現を見かけた経験や学習のコツを共有しましょう。特定のお店のレビューではありません。", "分享见过这个表达的经历或学习小贴士。这里的评价针对表达，不是具体店铺。", "分享看過這個表達的經驗或學習小技巧。這裡的評論針對表達，不是特定店家。", "Chia sẻ nơi bạn từng thấy cách diễn đạt này hoặc mẹo học. Đây không phải đánh giá một cửa hàng cụ thể.")
    "place" -> listOf("이 지점을 방문한 경험을 나눠 보세요.", "Share your experience at this specific location.", "この店舗を訪れた感想を共有しましょう。", "分享您到访这家门店的体验。", "分享您造訪這間店的體驗。", "Chia sẻ trải nghiệm tại địa điểm này.")
    "not_configured" -> listOf("공유 서버가 아직 연결되지 않았어요. 나의 메모는 기기에 저장할 수 있어요.", "The sharing server is not connected yet. You can still save private notes below.", "共有サーバーはまだ接続されていません。自分のメモは端末に保存できます。", "尚未连接共享服务器。您仍可在下方保存私人笔记。", "尚未連接分享伺服器。您仍可在下方儲存私人筆記。", "Chưa kết nối máy chủ chia sẻ. Bạn vẫn có thể lưu ghi chú riêng bên dưới.")
    "write" -> listOf("내 공개 후기", "My public review", "自分の公開レビュー", "我的公开评价", "我的公開評論", "Đánh giá công khai của tôi")
    "draft" -> listOf("사용 경험·학습 팁", "Experience or learning tip", "体験・学習のコツ", "使用体验或学习小贴士", "使用經驗或學習小技巧", "Trải nghiệm hoặc mẹo học")
    "satisfaction" -> listOf("방문 만족도", "Visit rating", "訪問の満足度", "到访满意度", "造訪滿意度", "Mức độ hài lòng")
    "usefulness" -> listOf("표현의 유용성", "How useful is this expression?", "表現の役立ち度", "表达的实用程度", "表達的實用程度", "Mức độ hữu ích của cách diễn đạt")
    "publish" -> listOf("공개 등록·수정", "Publish / update", "公開・更新", "公开发布／更新", "公開發布／更新", "Đăng / cập nhật công khai")
    "remove" -> listOf("내 공개 후기 삭제", "Delete my public review", "自分の公開レビューを削除", "删除我的公开评价", "刪除我的公開評論", "Xóa đánh giá công khai của tôi")
    "ownership" -> listOf("공개 후기는 작성한 기기에서 관리해요. 앱을 삭제하거나 데이터를 지우면 수정·삭제 권한을 복구할 수 없어요.", "Manage your public review on this device. Uninstalling the app or clearing its data removes your ability to edit or delete it.", "公開レビューは投稿した端末で管理します。アプリの削除やデータ消去後は編集・削除の権限を復元できません。", "公开评价由发布设备管理。卸载应用或清除数据后，将无法恢复修改、删除权限。", "公開評論由發布裝置管理。解除安裝或清除資料後，將無法恢復修改、刪除權限。", "Quản lý đánh giá trên thiết bị đã đăng. Gỡ ứng dụng hoặc xóa dữ liệu sẽ làm mất quyền sửa và xóa.")
    "refresh" -> listOf("후기 새로고침", "Refresh reviews", "レビューを更新", "刷新评价", "重新整理評論", "Tải lại đánh giá")
    "empty" -> listOf("아직 공개 후기가 없어요. 첫 경험을 나눠 주세요.", "No public reviews yet. Be the first to share.", "公開レビューはまだありません。最初の体験を共有しましょう。", "还没有公开评价，来分享第一条吧。", "還沒有公開評論，來分享第一則吧。", "Chưa có đánh giá công khai. Hãy là người đầu tiên chia sẻ.")
    "more" -> listOf("후기 더 보기", "More reviews", "もっと見る", "查看更多评价", "查看更多評論", "Xem thêm đánh giá")
    "report" -> listOf("신고", "Report", "報告", "举报", "檢舉", "Báo cáo")
    "error" -> listOf("공유 요청을 완료하지 못했어요. 연결을 확인하고 다시 시도해 주세요. 입력 내용은 유지했어요.", "The sharing request failed. Check your connection and try again. Your draft was kept.", "共有の処理が完了しませんでした。接続を確認して再試行してください。入力内容は保持しています。", "共享请求未完成。请检查网络后重试，输入内容已保留。", "分享請求未完成。請檢查網路後重試，輸入內容已保留。", "Chưa hoàn tất yêu cầu. Kiểm tra kết nối và thử lại. Bản nháp vẫn được giữ.")
    "moderated" -> listOf("운영자가 숨긴 후기는 다시 공개할 수 없어요.", "A review hidden by a moderator cannot be republished.", "運営が非表示にしたレビューは再公開できません。", "管理员隐藏的评价无法重新发布。", "管理員隱藏的評論無法重新發布。", "Không thể đăng lại đánh giá đã bị quản trị viên ẩn.")
    "rate_limited" -> listOf("요청이 많아요. 잠시 후 다시 시도해 주세요.", "Too many requests. Please try again shortly.", "リクエストが多すぎます。少し待ってから再試行してください。", "请求过多，请稍后重试。", "請求過多，請稍後重試。", "Có quá nhiều yêu cầu. Vui lòng thử lại sau.")
    "published" -> listOf("공개 후기를 저장했어요.", "Your public review was saved.", "公開レビューを保存しました。", "公开评价已保存。", "公開評論已儲存。", "Đã lưu đánh giá công khai.")
    "removed" -> listOf("공개 후기를 삭제했어요.", "Your public review was deleted.", "公開レビューを削除しました。", "公开评价已删除。", "公開評論已刪除。", "Đã xóa đánh giá công khai.")
    "reported" -> listOf("신고를 접수했어요.", "Your report was submitted.", "報告を受け付けました。", "举报已提交。", "檢舉已送出。", "Đã gửi báo cáo.")
    "confirm_public" -> listOf("다른 사용자에게 공개할까요?", "Publish for other users?", "ほかのユーザーに公開しますか？", "向其他用户公开吗？", "向其他使用者公開嗎？", "Công khai cho người dùng khác?")
    "public_notice" -> listOf("후기 내용·별점·익명 작성자 이름이 다른 사용자에게 표시됩니다. 나의 메모는 전송하지 않아요.", "Your review, rating and anonymous author name will be visible to other users. Private notes are not sent.", "本文・評価・匿名の投稿者名が公開されます。自分のメモは送信しません。", "评价内容、评分和匿名作者名称将向其他用户显示。私人笔记不会上传。", "評論內容、評分和匿名作者名稱將向其他使用者顯示。私人筆記不會上傳。", "Nội dung, số sao và tên ẩn danh sẽ được công khai. Ghi chú riêng không được gửi đi.")
    "confirm_remove" -> listOf("내 공개 후기를 삭제할까요?", "Delete your public review?", "自分の公開レビューを削除しますか？", "删除您的公开评价吗？", "刪除您的公開評論嗎？", "Xóa đánh giá công khai của bạn?")
    "confirm_report" -> listOf("이 후기를 운영자에게 신고할까요?", "Report this review to the moderator?", "このレビューを運営に報告しますか？", "向管理员举报这条评价吗？", "向管理員檢舉這則評論嗎？", "Báo cáo đánh giá này cho quản trị viên?")
    "confirm" -> listOf("확인", "Confirm", "確認", "确认", "確認", "Xác nhận")
    "cancel" -> listOf("취소", "Cancel", "キャンセル", "取消", "取消", "Hủy")
    "memo" -> listOf("이 메모는 나만 볼 수 있어요.", "Only you can see this note.", "このメモは自分だけが見られます。", "只有您能看到这条笔记。", "只有您能看到這則筆記。", "Chỉ bạn mới xem được ghi chú này.")
    else -> error("Unknown community text: $key")
})[language.ordinal]
