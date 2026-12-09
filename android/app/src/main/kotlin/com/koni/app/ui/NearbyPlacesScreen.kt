package com.koni.app.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koni.core.*
import java.net.URLEncoder
import java.util.Locale

@Composable
fun NearbyPlacesScreen(vm: NearbyPlacesViewModel, sign: Sign?, language: AppLanguage, onReview: ((NearbyPlace) -> Unit)? = null, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val profile = NearbyPlacesRules.profile(sign)
    var travelMode by rememberSaveable { mutableStateOf(TravelMode.WALK.name) }
    LaunchedEffect(vm) { vm.loadMapCapabilities() }
    var askedPermission by rememberSaveable { mutableStateOf(false) }
    var permissionAttemptFollowup by rememberSaveable { mutableStateOf(false) }
    var permissionBlocked by rememberSaveable { mutableStateOf(false) }
    var permissionMessage by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val allowed = grants.values.any { it }
        if (allowed && profile != null) { permissionBlocked = false; permissionMessage = false; vm.find(profile) }
        else {
            permissionMessage = true
            val activity = context as? Activity
            permissionBlocked = permissionAttemptFollowup && activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION) &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }
    BackHandler(onBack = onBack)
    DisposableEffect(vm) { onDispose { vm.reset() } }
    val copy = nearbyCopy(language)
    fun request() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) { if (profile != null) vm.find(profile) }
        else { permissionAttemptFollowup = askedPermission; askedPermission = true; launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) }
    }
    fun openSettings(app: Boolean) {
        runCatching {
            context.startActivity(Intent(if (app) Settings.ACTION_APPLICATION_DETAILS_SETTINGS else Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                if (app) data = Uri.fromParts("package", context.packageName, null)
            })
        }
    }
    val errorText = when (state.error) {
        NearbyFailureCode.PERMISSION_DENIED -> copy.permission
        NearbyFailureCode.LOCATION_DISABLED -> copy.locationOff
        NearbyFailureCode.LOCATION_TIMEOUT -> copy.timeout
        NearbyFailureCode.LOCATION_UNAVAILABLE -> copy.locationUnavailable
        NearbyFailureCode.OFFLINE -> copy.offline
        NearbyFailureCode.NOT_CONFIGURED -> copy.notConfigured
        NearbyFailureCode.RATE_LIMITED -> copy.rateLimited
        NearbyFailureCode.INVALID_REQUEST -> copy.invalid
        NearbyFailureCode.PROVIDER_UNAVAILABLE -> copy.providerUnavailable
        NearbyFailureCode.CANCELLED, null -> null
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp).testTag("screen_NEARBY"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("nearby_back")) { Text("‹  ${copy.back}") }
            Text(copy.title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(48.dp))
        }
        if (profile == null) {
            Text(copy.unsupported, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("nearby_unsupported"))
        } else {
            Text(copy.heading(if (language == AppLanguage.KO) profile.label else sign?.localized(language)?.meaning.orEmpty()), style = MaterialTheme.typography.headlineSmall)
            Text(copy.privacy, style = MaterialTheme.typography.bodySmall)
            Button(onClick = ::request, enabled = !state.loading, modifier = Modifier.fillMaxWidth().testTag("nearby_find")) {
                Text(if (state.loading) copy.loading else if (state.searched) copy.retry else copy.find)
            }
            if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (permissionMessage) {
                Text(if (permissionBlocked) copy.permissionBlocked else copy.permission, color = MaterialTheme.colorScheme.error)
                if (permissionBlocked) OutlinedButton(onClick = { openSettings(true) }, modifier = Modifier.testTag("nearby_app_settings")) { Text(copy.appSettings) }
            }
            if (state.error == NearbyFailureCode.LOCATION_DISABLED) OutlinedButton(onClick = { openSettings(false) }, modifier = Modifier.testTag("nearby_location_settings")) { Text(copy.locationSettings) }
            if (errorText != null) Text(errorText, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("nearby_error"))
            state.accuracyMeters?.let { Text(copy.accuracy(it), style = MaterialTheme.typography.labelSmall) }
            if (state.searched && state.error == null && state.places.isEmpty()) Text(copy.noResults, modifier = Modifier.testTag("nearby_empty"))
            if (state.places.isNotEmpty()) Text(copy.resultCount(state.places.size), style = MaterialTheme.typography.titleMedium)
            if (state.places.isNotEmpty()) {
                Text(routeModeLabel(language), style = MaterialTheme.typography.titleSmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TravelMode.entries.forEach { mode ->
                        FilterChip(selected = travelMode == mode.name, onClick = { travelMode = mode.name },
                            label = { Text(travelModeLabel(language, mode)) }, modifier = Modifier.testTag("route_mode_${mode.name.lowercase(Locale.ROOT)}"))
                    }
                }
            }
            if (state.places.isNotEmpty()) LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                items(state.places, key = { it.id }) { place ->
                    ElevatedCard(Modifier.fillMaxWidth().testTag("nearby_place_${place.id}")) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(place.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Text(formatNearbyDistance(place.distanceMeters), color = MaterialTheme.colorScheme.primary)
                            }
                            Text(place.address.ifBlank { copy.noAddress }, style = MaterialTheme.typography.bodySmall)
                            if (place.phone.isNotBlank()) Text(place.phone, style = MaterialTheme.typography.bodySmall)
                            if (onReview != null) OutlinedButton(onClick = { onReview(place) }, modifier = Modifier.fillMaxWidth().testTag("nearby_reviews_${place.id}")) {
                                Text(communityText(language, "title"))
                            }
                            val origin = state.origin
                            if (origin != null) {
                                val mode = TravelMode.entries.firstOrNull { it.name == travelMode } ?: TravelMode.WALK
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(onClick = { openMap(uriHandler, MapLinkRules.kakaoDirections(origin, place, mode)) }, modifier = Modifier.weight(1f).testTag("route_kakao_${place.id}")) { Text("Kakao") }
                                    TextButton(onClick = { openMap(uriHandler, MapLinkRules.googleDirections(origin, place, mode)) }, modifier = Modifier.weight(1f).testTag("route_google_${place.id}")) { Text("Google") }
                                    TextButton(onClick = { openMap(uriHandler, MapLinkRules.naverAppDirections(context.packageName, origin, place, mode), MapLinkRules.naverWebSearchFallback(place)) }, modifier = Modifier.weight(1f).testTag("route_naver_${place.id}")) { Text("Naver") }
                                    if (mode == TravelMode.CAR && state.tmapEnabled) TextButton(onClick = {
                                        val baseUrl = com.koni.app.BuildConfig.NEARBY_API_BASE_URL
                                        runCatching { openMap(uriHandler, MapLinkRules.tmapProxyRoute(baseUrl, place)) }
                                    }, modifier = Modifier.weight(1f).testTag("route_tmap_${place.id}")) { Text("T map") }
                                }
                            } else TextButton(onClick = { openMap(uriHandler, "https://www.google.com/maps/search/?api=1&query=${encode(place.name + " " + place.address)}") }) { Text(copy.map) }
                        }
                    }
                }
            }
        }
        HorizontalDivider()
        Text(copy.directSearch, style = MaterialTheme.typography.titleMedium)
        Text(copy.directSearchHint, style = MaterialTheme.typography.bodySmall)
        if (profile != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { openMap(uriHandler, "https://map.kakao.com/link/search/${encode(profile.query)}") }, modifier = Modifier.weight(1f).testTag("nearby_kakao_search")) { Text("Kakao") }
            OutlinedButton(onClick = { openMap(uriHandler, "https://map.naver.com/p/search/${encode(profile.query)}") }, modifier = Modifier.weight(1f).testTag("nearby_naver_search")) { Text("Naver") }
            OutlinedButton(onClick = { openMap(uriHandler, "https://www.google.com/maps/search/?api=1&query=${encode(profile.query)}") }, modifier = Modifier.weight(1f).testTag("nearby_google_search")) { Text("Google") }
        }
    }
}

private fun openMap(handler: androidx.compose.ui.platform.UriHandler, url: String, fallback: String? = null) {
    val opened = runCatching { handler.openUri(url) }.isSuccess
    if (!opened && fallback != null) runCatching { handler.openUri(fallback) }
}
private fun encode(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())
private fun formatNearbyDistance(meters: Double): String = if (meters >= 1000) String.format(Locale.getDefault(), "%.1f km", meters / 1000) else "${meters.toInt()} m"

private fun routeModeLabel(language: AppLanguage) = listOf("이동 방법", "Travel mode", "移動手段", "出行方式", "移動方式", "Phương tiện")[language.ordinal]
private fun travelModeLabel(language: AppLanguage, mode: TravelMode): String = when (mode) {
    TravelMode.WALK -> listOf("도보", "Walk", "徒歩", "步行", "步行", "Đi bộ")
    TravelMode.TRANSIT -> listOf("대중교통", "Transit", "公共交通", "公共交通", "大眾運輸", "Phương tiện công cộng")
    TravelMode.CAR -> listOf("자동차", "Car", "車", "驾车", "開車", "Ô tô")
}[language.ordinal]

private data class NearbyCopy(
    val title: String, val back: String, val privacy: String, val find: String, val loading: String, val retry: String,
    val noResults: String, val directSearch: String, val directSearchHint: String, val map: String, val noAddress: String,
    val permission: String, val permissionBlocked: String, val appSettings: String, val locationOff: String, val locationSettings: String,
    val timeout: String, val locationUnavailable: String, val offline: String, val notConfigured: String, val rateLimited: String,
    val invalid: String, val providerUnavailable: String, val unsupported: String,
    val heading: (String) -> String, val accuracy: (Double) -> String, val resultCount: (Int) -> String,
)

private fun nearbyCopy(language: AppLanguage): NearbyCopy = listOf(
    NearbyCopy("주변 장소", "뒤로", "현재 위치는 주변 검색에만 쓰고 저장하지 않아요. 검색 시 위치와 검색어가 지도 서비스에 전송됩니다.", "내 위치로 찾기", "현재 위치와 주변 장소를 확인하고 있어요…", "다시 찾기", "반경 20km 안에 결과가 없어요. 아래 지도에서 직접 검색해 보세요.", "지도에서 직접 검색", "앱 검색 결과가 다르거나 서비스를 사용할 수 없으면 지도에서 직접 확인할 수 있어요.", "지도에서 보기", "주소 정보 없음", "위치 권한이 필요해요. 정밀 위치 또는 대략적 위치를 허용해 주세요.", "위치 권한이 차단됐어요. 앱 설정에서 위치 권한을 허용해 주세요.", "앱 설정 열기", "기기 위치가 꺼져 있어요. 위치 설정을 켠 뒤 다시 시도해 주세요.", "위치 설정", "위치 확인 시간이 초과됐어요. 다시 시도해 주세요.", "현재 위치를 확인할 수 없어요. 위치 설정을 확인해 주세요.", "인터넷 연결을 확인한 뒤 다시 시도해 주세요.", "주변 장소 검색 서버가 아직 설정되지 않았어요. 아래 지도에서 직접 검색해 주세요.", "요청 한도에 도달했어요. 잠시 후 다시 시도하거나 지도에서 직접 검색해 주세요.", "검색 요청을 확인할 수 없어요.", "지도 서비스가 응답하지 않아요. 잠시 후 다시 시도해 주세요.", "이 간판 표현의 주변 검색은 지원하지 않아요.", { "${it} 주변 장소" }, { "위치 정확도 약 ${it.toInt()}m" }, { "가까운 장소 ${it}곳 · 직선거리 순" }),
    NearbyCopy("Nearby places", "Back", "Your location is used only for nearby search and is not saved. The map provider receives your location and query.", "Search near me", "Getting your location and nearby places…", "Search again", "No results within 20 km. Try searching directly in a map app.", "Search maps directly", "If nearby search is unavailable or results differ, check the map directly.", "Open map", "Address unavailable", "Location permission is required. Allow precise or approximate location.", "Location permission is blocked. Allow it in app settings.", "App settings", "Device location is off. Turn on location and try again.", "Location settings", "Location request timed out. Try again.", "Could not determine your location. Check location settings.", "Check your internet connection and try again.", "Nearby search service is not configured. Search directly in a map app.", "Request limit reached. Try later or search maps directly.", "The search request is invalid.", "The map service did not respond. Try again later.", "Nearby search is not supported for this sign.", { "Places near ${it}" }, { "Location accuracy about ${it.toInt()} m" }, { "${it} nearby places · straight-line distance" }),
    NearbyCopy("近くの場所", "戻る", "位置情報は周辺検索のみに使われ、保存されません。検索時に地図サービスへ位置と検索語が送信されます。", "現在地の近くを検索", "現在地と周辺を確認しています…", "再検索", "20km以内に見つかりません。地図アプリで直接検索してください。", "地図で直接検索", "周辺検索が使えない場合や結果が異なる場合は、地図で確認できます。", "地図を開く", "住所情報なし", "位置情報の許可が必要です。正確な位置またはおおよその位置を許可してください。", "位置情報がブロックされています。アプリ設定で許可してください。", "アプリ設定", "端末の位置情報がオフです。設定をオンにして再試行してください。", "位置情報設定", "位置情報の取得がタイムアウトしました。再試行してください。", "現在地を確認できません。位置情報設定をご確認ください。", "インターネット接続を確認して再試行してください。", "周辺検索サービスが未設定です。地図アプリで直接検索してください。", "リクエスト上限です。後ほど再試行するか地図で検索してください。", "検索リクエストが無効です。", "地図サービスから応答がありません。後ほど再試行してください。", "この看板の周辺検索には対応していません。", { "${it}周辺の場所" }, { "位置精度 約${it.toInt()}m" }, { "近くの場所 ${it}件 · 直線距離順" }),
    NearbyCopy("附近地点", "返回", "位置仅用于附近搜索，不会保存。搜索时，地图服务会收到您的位置和搜索词。", "搜索附近地点", "正在查找位置和附近地点…", "重新搜索", "20公里范围内没有结果，请在地图应用中直接搜索。", "直接搜索地图", "附近搜索不可用或结果不同，请直接查看地图。", "打开地图", "暂无地址", "需要位置权限，请允许精确或大致位置。", "位置权限已被阻止，请在应用设置中允许。", "应用设置", "设备定位已关闭，请开启后重试。", "位置设置", "获取位置超时，请重试。", "无法确定当前位置，请检查位置设置。", "请检查网络连接后重试。", "附近搜索服务尚未配置，请在地图应用中直接搜索。", "请求次数已达上限，请稍后重试或直接搜索地图。", "搜索请求无效。", "地图服务未响应，请稍后重试。", "此标牌暂不支持附近搜索。", { "${it}附近的地点" }, { "位置精度约${it.toInt()}米" }, { "附近${it}个地点 · 直线距离" }),
    NearbyCopy("附近地點", "返回", "位置僅用於附近搜尋，不會儲存。搜尋時，地圖服務會收到您的位置和搜尋詞。", "搜尋附近地點", "正在查找位置和附近地點…", "重新搜尋", "20公里範圍內沒有結果，請在地圖應用中直接搜尋。", "直接搜尋地圖", "附近搜尋無法使用或結果不同時，請直接查看地圖。", "開啟地圖", "沒有地址資訊", "需要位置權限，請允許精確或大概位置。", "位置權限已封鎖，請在應用程式設定中允許。", "應用程式設定", "裝置定位已關閉，請開啟後重試。", "位置設定", "取得位置逾時，請重試。", "無法確認目前位置，請檢查位置設定。", "請檢查網路連線後重試。", "附近搜尋服務尚未設定，請在地圖應用程式中直接搜尋。", "已達請求上限，請稍後重試或直接搜尋地圖。", "搜尋請求無效。", "地圖服務沒有回應，請稍後重試。", "此標牌暫不支援附近搜尋。", { "${it}附近的地點" }, { "位置精確度約${it.toInt()}公尺" }, { "附近${it}個地點 · 直線距離" }),
    NearbyCopy("Địa điểm gần đây", "Quay lại", "Vị trí chỉ dùng để tìm địa điểm gần đây và không được lưu. Dịch vụ bản đồ sẽ nhận vị trí và từ khóa tìm kiếm.", "Tìm quanh tôi", "Đang tìm vị trí và địa điểm gần đây…", "Tìm lại", "Không có kết quả trong 20 km. Hãy tìm trực tiếp trên ứng dụng bản đồ.", "Tìm trực tiếp trên bản đồ", "Nếu tìm kiếm gần đây không khả dụng hoặc kết quả khác, hãy kiểm tra bản đồ trực tiếp.", "Mở bản đồ", "Không có địa chỉ", "Cần quyền vị trí. Hãy cho phép vị trí chính xác hoặc gần đúng.", "Quyền vị trí bị chặn. Hãy cho phép trong cài đặt ứng dụng.", "Cài đặt ứng dụng", "Vị trí thiết bị đang tắt. Hãy bật rồi thử lại.", "Cài đặt vị trí", "Đã hết thời gian lấy vị trí. Hãy thử lại.", "Không thể xác định vị trí. Hãy kiểm tra cài đặt vị trí.", "Hãy kiểm tra kết nối Internet rồi thử lại.", "Dịch vụ tìm kiếm gần đây chưa được cấu hình. Hãy tìm trực tiếp trên bản đồ.", "Đã đạt giới hạn yêu cầu. Hãy thử lại sau hoặc tìm trực tiếp trên bản đồ.", "Yêu cầu tìm kiếm không hợp lệ.", "Dịch vụ bản đồ không phản hồi. Hãy thử lại sau.", "Chưa hỗ trợ tìm gần đây cho biển hiệu này.", { "Địa điểm gần ${it}" }, { "Độ chính xác vị trí khoảng ${it.toInt()} m" }, { "${it} địa điểm gần đây · theo đường chim bay" }),
)[language.ordinal]
