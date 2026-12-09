package com.koni.app.di

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import android.content.Context
import com.koni.adapters.BundledCatalogAdapter
import com.koni.adapters.BundledImageAdapter
import com.koni.adapters.RoomLearningStore
import com.koni.adapters.StoredOnboarding
import com.koni.adapters.AndroidLanguagePreference
import com.koni.adapters.AndroidPronunciation
import com.koni.adapters.AndroidImagePreparation
import com.koni.adapters.AndroidKoreanOcr
import com.koni.adapters.AndroidCurrentLocation
import com.koni.adapters.HttpsNearbySearchAdapter
import com.koni.adapters.HttpsMapCapabilitiesAdapter
import com.koni.adapters.AndroidOfflineDocumentAdapter
import com.koni.adapters.AndroidOfflineImages
import com.koni.adapters.MyMemoryTranslationAdapter
import com.koni.app.ui.HomeViewModel
import com.koni.app.ui.LearningViewModel
import com.koni.app.ui.QuizViewModel
import com.koni.app.ui.PronunciationViewModel
import com.koni.app.ui.PhotoCaptureViewModel
import com.koni.app.ui.TravelNotebookViewModel
import com.koni.app.ui.PlaceJournalViewModel
import com.koni.app.ui.NearbyPlacesViewModel
import com.koni.app.ui.OfflineStudyViewModel
import com.koni.core.QuizRules
import com.koni.core.PlayPronunciation
import com.koni.core.PreparePhotoInput
import com.koni.core.RecognizeKoreanText
import com.koni.core.TranslateConfirmedText
import com.koni.core.PrepareQuizCommit
import com.koni.core.LearningRules
import com.koni.core.PrepareLearningCommit
import com.koni.core.LoadHome
import com.koni.adapters.ApplicationInfoAdapter
import com.koni.adapters.SystemIdSource
import com.koni.adapters.SystemRandomSource
import com.koni.app.ui.ShellViewModel
import com.koni.core.ApplicationInfoPort
import com.koni.core.ExecutionContexts
import com.koni.core.GetApplicationInfo
import com.koni.core.IdSource
import com.koni.core.RandomSource
import java.time.Clock
import kotlinx.coroutines.Dispatchers

/** Composition root. Consumers receive constructors/factories, never this container. */
internal class AppContainer(
    context: Context,
    version: String,
    environment: String,
    applicationInfo: ApplicationInfoPort = ApplicationInfoAdapter(version, environment),
    val clock: Clock = Clock.systemUTC(),
    val random: RandomSource = SystemRandomSource(),
    val ids: IdSource = SystemIdSource(),
    val execution: ExecutionContexts = ExecutionContexts(Dispatchers.IO, Dispatchers.Default, Dispatchers.Main.immediate),
) {
    private val room = RoomLearningStore.open(context, execution.io)
    val learningStore: com.koni.core.LearningStore = room
    private val quizStore: com.koni.core.QuizStore = room.quizStore()
    private val pronunciationPort = AndroidPronunciation(context.applicationContext, execution.main)
    private val getApplicationInfo = GetApplicationInfo(applicationInfo)
    val shellFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer { ShellViewModel(getApplicationInfo) }
        val catalog = BundledCatalogAdapter(context.applicationContext.assets, execution.io)
        val onboarding = StoredOnboarding(learningStore, ids)
        val language = AndroidLanguagePreference(context, execution.io)
        val images = BundledImageAdapter(context.applicationContext.assets, execution.io)
        val photoImages = AndroidImagePreparation(context.applicationContext, execution.io)
        val recognizeKoreanText = RecognizeKoreanText(AndroidKoreanOcr())
        val translateConfirmedText = TranslateConfirmedText(MyMemoryTranslationAdapter(execution.io))
        val deviceLanguages = context.resources.configuration.locales.let { locales ->
            List(locales.size()) { locales[it].toLanguageTag() }
        }
        initializer { HomeViewModel(LoadHome(catalog, onboarding, language, deviceLanguages), onboarding, language, images, clock, execution.computation, execution.main, createSavedStateHandle()) }
        initializer { LearningViewModel(learningStore, LearningRules(clock, ids), PrepareLearningCommit(ids), catalog, execution.main, createSavedStateHandle()) }
        initializer { QuizViewModel(quizStore, learningStore, catalog, QuizRules(random, ids), PrepareQuizCommit(ids), execution.main) }
        initializer { TravelNotebookViewModel(room.travelNotebook(), execution.io) }
        initializer { PlaceJournalViewModel(room.travelNotebook(), createSavedStateHandle()) }
        val communityPort = com.koni.adapters.HttpsCommunityReviews(context.applicationContext, com.koni.app.BuildConfig.COMMUNITY_API_BASE_URL, execution.io)
        initializer { com.koni.app.ui.CommunityReviewsViewModel(communityPort, createSavedStateHandle()) }
        val nearbyPort = HttpsNearbySearchAdapter(com.koni.app.BuildConfig.NEARBY_API_BASE_URL, execution.io)
        val mapCapabilities = HttpsMapCapabilitiesAdapter(com.koni.app.BuildConfig.NEARBY_API_BASE_URL, execution.io)
        val currentLocation = AndroidCurrentLocation(context.applicationContext)
        initializer { NearbyPlacesViewModel(currentLocation, com.koni.core.SearchNearbyPlaces(nearbyPort), execution.io, mapCapabilities) }
        initializer { PronunciationViewModel(pronunciationPort, PlayPronunciation(pronunciationPort), execution.main) }
        initializer { PhotoCaptureViewModel(PreparePhotoInput(photoImages), photoImages, ids, execution.main, createSavedStateHandle(), recognizeKoreanText, translateConfirmedText, room.photoStore()) }
        initializer { OfflineStudyViewModel(com.koni.core.BuildOfflineStudyHtml(AndroidOfflineImages(images, execution.io), clock), AndroidOfflineDocumentAdapter(context.applicationContext, execution.io), execution.main, clock, execution.computation) }
    }
}
