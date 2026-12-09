package com.koni.app.ui

import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Surface
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.koni.app.R
import com.koni.app.navigation.CaptureRoute
import com.koni.app.navigation.HomeRoute
import com.koni.app.navigation.LearnRoute
import com.koni.app.navigation.MoreRoute
import com.koni.app.navigation.NotebookRoute
import com.koni.app.navigation.JournalRoute
import com.koni.app.navigation.RestaurantGuideRoute
import com.koni.app.navigation.TopLevelTab
import com.koni.app.navigation.NearbyPlacesRoute
import com.koni.core.Sign
import com.koni.core.ReviewSubject
import com.koni.core.LearningSnapshot
import kotlinx.coroutines.launch

@Composable
fun KoniShell(viewModel: ShellViewModel, home: HomeViewModel, learning: LearningViewModel, quiz: QuizViewModel, audio: PronunciationViewModel? = null, capture: PhotoCaptureViewModel? = null, notebook: TravelNotebookViewModel? = null, journal: PlaceJournalViewModel? = null, nearby: NearbyPlacesViewModel? = null, offline: OfflineStudyViewModel? = null, community: CommunityReviewsViewModel? = null) {
    ObserveLearningLifecycle(learning)
    audio?.let { ObservePronunciationLifecycle(it) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val homeState by home.state.collectAsStateWithLifecycle()
    val learningState by learning.state.collectAsStateWithLifecycle()
    val quizState by quiz.state.collectAsStateWithLifecycle()
    val captureState by (capture?.state ?: kotlinx.coroutines.flow.MutableStateFlow(PhotoCaptureUiState())).collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var showQuiz by rememberSaveable { mutableStateOf(false) }
    var journalReturnTab by rememberSaveable { mutableStateOf(TopLevelTab.NOTEBOOK) }
    var guideReturnTab by rememberSaveable { mutableStateOf(TopLevelTab.LEARN) }
    var restaurantSignId by rememberSaveable { mutableStateOf<String?>(null) }
    var nearbySignId by rememberSaveable { mutableStateOf<String?>(null) }
    var nearbyReturnTab by rememberSaveable { mutableStateOf(TopLevelTab.HOME) }
    var morePage by rememberSaveable { mutableStateOf("menu") }
    var captureLibrary by rememberSaveable { mutableStateOf(false) }
    val navigation = rememberNavController()
    LaunchedEffect(learningState.error) {
        if (learningState.error == "corrupt_learning") {
            navigation.navigate(LearnRoute) { launchSingleTop = true }
        }
    }
    LaunchedEffect(learningState.stored, homeState.error) {
        if (learningState.stored != null && homeState.error == "load_failed") home.reload()
    }
    val entry by navigation.currentBackStackEntryAsState()
    val selected = when {
        entry?.destination?.hasRoute<LearnRoute>() == true -> TopLevelTab.LEARN
        entry?.destination?.hasRoute<CaptureRoute>() == true -> TopLevelTab.CAPTURE
        entry?.destination?.hasRoute<NotebookRoute>() == true -> TopLevelTab.NOTEBOOK
        entry?.destination?.hasRoute<JournalRoute>() == true -> journalReturnTab
        entry?.destination?.hasRoute<RestaurantGuideRoute>() == true -> guideReturnTab
        entry?.destination?.hasRoute<NearbyPlacesRoute>() == true -> nearbyReturnTab
        entry?.destination?.hasRoute<MoreRoute>() == true -> TopLevelTab.MORE
        else -> TopLevelTab.HOME
    }
    BackHandler(enabled = selected == TopLevelTab.LEARN && learningState.showLesson && !showQuiz) { learning.picker() }
    BackHandler(enabled = selected == TopLevelTab.LEARN && showQuiz) { showQuiz = false }
    BackHandler(enabled = selected == TopLevelTab.MORE && morePage != "menu") { morePage = if (morePage == "sources-settings") "settings" else "menu" }
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (homeState.snapshot != null && !(selected == TopLevelTab.LEARN && (learningState.showLesson || showQuiz))) {
            Surface(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(32.dp), color = Color.White, border = BorderStroke(1.dp, ReferenceLine), shadowElevation = 3.dp) {
            NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp, windowInsets = WindowInsets(0, 0, 0, 0)) {
                TopLevelTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selected,
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = ReferenceBlue, selectedTextColor = ReferenceBlue,
                            indicatorColor = Color(0xFFE9EDFF), unselectedIconColor = ReferenceMuted, unselectedTextColor = ReferenceMuted),
                        onClick = {
                            if (tab == TopLevelTab.LEARN) learning.picker()
                            if (tab == TopLevelTab.MORE) morePage = "menu"
                            if (tab == TopLevelTab.CAPTURE) captureLibrary = false
                            navigation.openTab(tab)
                        },
                        icon = { TabIcon(tab) },
                        label = {
                            val key = when (tab) {
                                TopLevelTab.HOME -> "home"
                                TopLevelTab.LEARN -> "learn"
                                TopLevelTab.CAPTURE -> "photo"
                                TopLevelTab.NOTEBOOK -> "saved"
                                TopLevelTab.MORE -> "more"
                            }
                            val snapshot = homeState.snapshot
                            Text(snapshot?.catalog?.label(snapshot.language, key) ?: stringResource(tab.label()))
                        },
                        modifier = Modifier.testTag("tab_${tab.name}"),
                    )
                }
            }
            }
            }
        },
    ) { padding ->
        NavHost(navigation, startDestination = HomeRoute, modifier = Modifier.padding(padding)) {
            composable<HomeRoute> { HomeScreen(home, homeState, audio,
                onLearn = { learning.open(home.state.value.scope); navigation.openTab(TopLevelTab.LEARN) },
                onNearby = { sign -> nearbyReturnTab = TopLevelTab.HOME; nearbySignId = sign.id; navigation.navigate(NearbyPlacesRoute) }) }
            composable<LearnRoute> {
                val language = homeState.snapshot?.language ?: com.koni.core.AppLanguage.EN
                if (showQuiz) QuizScreen(quiz, quizState, language, audio, homeState.saving, homeState.error != null,
                    onLanguage = { selectedLanguage -> scope.launch(home.main) { home.changeLanguage(selectedLanguage) } }) { showQuiz = false }
                else LearningScreen(learning, learningState, home, language, audio, notebook, onQuiz = { quiz.reload(); showQuiz = true }, onReadPhoto = { sign ->
                    capture?.chooseBundled(sign.imagePath)
                    if (capture != null) navigation.openTab(TopLevelTab.CAPTURE)
                }, onReview = { sign -> journalReturnTab = TopLevelTab.LEARN; journal?.open(sign.imagePath); community?.open(ReviewSubject("expression", sign.id, sign.ko)); navigation.navigate(JournalRoute) },
                    onRestaurantGuide = { sign -> guideReturnTab = TopLevelTab.LEARN; restaurantSignId = sign.id; audio?.stop(); navigation.navigate(RestaurantGuideRoute) },
                    onNearby = { sign -> nearbyReturnTab = TopLevelTab.LEARN; nearbySignId = sign.id; navigation.navigate(NearbyPlacesRoute) }) {
                    learning.picker(); navigation.openTab(TopLevelTab.HOME)
                }
            }
            composable<CaptureRoute> { if (capture == null) FoundationScreen(TopLevelTab.CAPTURE, R.string.capture_heading, R.string.capture_pending, state)
                else PhotoCaptureScreen(capture, captureState, homeState.snapshot?.language ?: com.koni.core.AppLanguage.EN, homeState.snapshot?.catalog, onHome = { navigation.openTab(TopLevelTab.HOME) }, openLibrary = captureLibrary) }
            composable<NotebookRoute> { if (notebook == null) FoundationScreen(TopLevelTab.NOTEBOOK, R.string.notebook_heading, R.string.notebook_pending, state)
                else TravelNotebookScreen(notebook, home, homeState, onHome = { navigation.openTab(TopLevelTab.HOME) }, onJournal = { placeId ->
                    val savedSignId = notebook.state.value.places.firstOrNull { it.placeId == placeId }?.signId
                    val savedSign = homeState.snapshot?.catalog?.signs?.firstOrNull { it.id == savedSignId }
                    if (savedSign != null) community?.open(ReviewSubject("expression", savedSign.id, savedSign.ko)) else community?.clear()
                    journalReturnTab = TopLevelTab.NOTEBOOK; journal?.open(placeId); navigation.navigate(JournalRoute)
                }, onRestaurantGuide = { sign -> guideReturnTab = TopLevelTab.NOTEBOOK; restaurantSignId = sign.id; audio?.stop(); navigation.navigate(RestaurantGuideRoute) }) }
            composable<JournalRoute> { if (journal == null) FoundationScreen(TopLevelTab.NOTEBOOK, R.string.notebook_heading, R.string.notebook_pending, state)
                else PlaceJournalScreen(journal, homeState.snapshot?.language ?: com.koni.core.AppLanguage.EN, homeState.snapshot?.catalog, community) { navigation.popBackStack() } }
            composable<RestaurantGuideRoute> {
                val catalog = homeState.snapshot?.catalog
                val sign = catalog?.signs?.firstOrNull { it.id == restaurantSignId }
                RestaurantGuideScreen(sign, catalog, homeState.snapshot?.language ?: com.koni.core.AppLanguage.EN, audio) { navigation.popBackStack() }
            }
            composable<NearbyPlacesRoute> {
                val sign = homeState.snapshot?.catalog?.signs?.firstOrNull { it.id == nearbySignId }
                if (nearby == null) Text("Nearby search unavailable")
                else NearbyPlacesScreen(nearby, sign, homeState.snapshot?.language ?: com.koni.core.AppLanguage.EN,
                    onReview = { place ->
                        journalReturnTab = nearbyReturnTab
                        journal?.open("place:kakao:${place.id}")
                        community?.open(ReviewSubject("place", "kakao:${place.id}", place.name, place.address))
                        navigation.navigate(JournalRoute)
                    }) { navigation.popBackStack() }
            }
            composable<MoreRoute> {
                val language = homeState.snapshot?.language ?: com.koni.core.AppLanguage.EN
                when (morePage) {
                    "settings" -> SettingsScreen(home, homeState, learning, learningState, onBack = { morePage = "menu" })
                    "sources", "sources-settings" -> MoreDetail(
                        title = if (morePage == "sources-settings") moreTitle(language, "sources") else moreTitle(language, "sources"),
                        onBack = { morePage = if (morePage == "sources-settings") "settings" else "menu" }) {
                        PhotoSourcesScreen(homeState.snapshot?.catalog, language)
                    }
                    "offline" -> MoreDetail(moreTitle(language, "offline"), onBack = { morePage = "menu" }) {
                        if (offline == null) Text(moreMessage(language), style = MaterialTheme.typography.bodyLarge)
                        else OfflineStudyScreen(offline, homeState.snapshot?.catalog, language, learningState.stored?.learning ?: LearningSnapshot())
                    }
                    else -> MoreScreen(learning, learningState, language,
                        onOffline = { morePage = "offline" }, onSettings = { morePage = "settings" },
                        onHome = { navigation.openTab(TopLevelTab.HOME) })
                }
            }
        }
    }
}

private fun moreTitle(language: com.koni.core.AppLanguage, key: String) = when (key) {
    "sources" -> listOf("사진 출처", "Photo sources", "写真の出典", "照片来源", "相片來源", "Nguồn ảnh")[language.ordinal]
    else -> listOf("오프라인 학습", "Offline study", "オフライン学習", "离线学习", "離線學習", "Học ngoại tuyến")[language.ordinal]
}

private fun moreMessage(language: com.koni.core.AppLanguage) = listOf(
    "간판 사진과 뜻을 HTML 파일로 저장해 브라우저에서 오프라인으로 복습할 수 있어요.",
    "Save sign photos and meanings in an HTML file for offline browser review.",
    "看板の写真と意味をHTMLファイルに保存し、ブラウザーでオフライン復習できます。",
    "将招牌照片和释义保存为 HTML 文件，可在浏览器中离线复习。",
    "將招牌相片和釋義儲存為 HTML 檔案，可在瀏覽器中離線複習。",
    "Lưu ảnh biển hiệu và nghĩa vào HTML để ôn tập ngoại tuyến trong trình duyệt."
)[language.ordinal]

private fun NavHostController.openTab(tab: TopLevelTab) {
    val options = androidx.navigation.navOptions {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        // Restoring the start destination can restore its saved child stack (e.g. Learn).
        restoreState = tab != TopLevelTab.HOME
    }
    when (tab) {
        TopLevelTab.HOME -> navigate(HomeRoute, options)
        TopLevelTab.LEARN -> navigate(LearnRoute, options)
        TopLevelTab.CAPTURE -> navigate(CaptureRoute, options)
        TopLevelTab.NOTEBOOK -> navigate(NotebookRoute, options)
        TopLevelTab.MORE -> navigate(MoreRoute, options)
    }
}

@StringRes
private fun TopLevelTab.label(): Int = when (this) {
    TopLevelTab.HOME -> R.string.home
    TopLevelTab.LEARN -> R.string.learn
    TopLevelTab.CAPTURE -> R.string.capture
    TopLevelTab.NOTEBOOK -> R.string.notebook
    TopLevelTab.MORE -> R.string.more
}

@Composable
private fun FoundationScreen(tab: TopLevelTab, @StringRes title: Int, @StringRes pending: Int, state: ShellUiState) {
    Column(
        modifier = Modifier.fillMaxSize().testTag("screen_${tab.name}")
            .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.tagline), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(stringResource(title), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
            Column(modifier = Modifier.padding(PaddingValues(20.dp)), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.phase1_notice), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(pending), style = MaterialTheme.typography.bodyLarge)
            }
        }
        Text("${state.applicationInfo.version} · ${state.applicationInfo.environment}", style = MaterialTheme.typography.labelSmall)
    }
}
