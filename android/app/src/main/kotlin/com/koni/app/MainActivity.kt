package com.koni.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.koni.app.ui.KoniShell
import com.koni.app.ui.KoniTheme
import com.koni.app.ui.ShellViewModel
import com.koni.app.ui.HomeViewModel
import com.koni.app.ui.LearningViewModel
import com.koni.app.ui.QuizViewModel
import com.koni.app.ui.PronunciationViewModel
import com.koni.app.ui.PhotoCaptureViewModel
import com.koni.app.ui.TravelNotebookViewModel
import com.koni.app.ui.PlaceJournalViewModel
import com.koni.app.ui.NearbyPlacesViewModel
import com.koni.app.ui.OfflineStudyViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The prototype has a light palette even when the device uses dark mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        val factory = (application as KoniApplication).shellFactory
        setContent {
            KoniTheme {
                val shell: ShellViewModel = viewModel(factory = factory)
                val home: HomeViewModel = viewModel(factory = factory)
                val learning: LearningViewModel = viewModel(factory = factory)
                val quiz: QuizViewModel = viewModel(factory = factory)
                val pronunciation: PronunciationViewModel = viewModel(factory = factory)
                val capture: PhotoCaptureViewModel = viewModel(factory = factory)
                val notebook: TravelNotebookViewModel = viewModel(factory = factory)
                val journal: PlaceJournalViewModel = viewModel(factory = factory)
                val nearby: NearbyPlacesViewModel = viewModel(factory = factory)
                val offline: OfflineStudyViewModel = viewModel(factory = factory)
                val community: com.koni.app.ui.CommunityReviewsViewModel = viewModel(factory = factory)
                KoniShell(shell, home, learning, quiz, pronunciation, capture, notebook, journal, nearby, offline, community)
            }
        }
    }
}
