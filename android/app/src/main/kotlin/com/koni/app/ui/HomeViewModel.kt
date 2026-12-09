package com.koni.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.SavedStateHandle
import com.koni.core.AppLanguage
import com.koni.core.BundledImagePort
import com.koni.core.HomeSnapshot
import com.koni.core.LanguagePreferencePort
import com.koni.core.LoadHome
import com.koni.core.OnboardingPort
import com.koni.core.SignScope
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class HomeUiState(
    val snapshot: HomeSnapshot? = null, val scope: SignScope = SignScope.ALL,
    val todayId: String? = null, val saving: Boolean = false, val error: String? = null,
)

class HomeViewModel(
    private val loadHome: LoadHome, private val onboarding: OnboardingPort,
    private val language: LanguagePreferencePort, private val images: BundledImagePort,
    private val clock: Clock, val computation: CoroutineDispatcher, val main: CoroutineDispatcher,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val mutable = MutableStateFlow(HomeUiState(scope = SignScope.entries.find { it.name == savedState.get<String>("scope") } ?: SignScope.ALL))
    val state = mutable.asStateFlow()
    private val mutation = Mutex()
    private var loading: Job? = null
    init { reload() }

    fun reload() {
        loading?.cancel()
        loading = viewModelScope.launch {
            try {
                val snapshot = loadHome()
                mutable.value = mutable.value.copy(snapshot = snapshot, todayId = snapshot.catalog.today(clock).id, error = null)
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { mutable.value = mutable.value.copy(error = "load_failed") }
        }
    }

    fun refreshDate() {
        val catalog = mutable.value.snapshot?.catalog ?: return
        mutable.value = mutable.value.copy(todayId = catalog.today(clock).id)
    }

    suspend fun image(path: String): ByteArray = images.read(path)

    suspend fun begin(scope: SignScope): Boolean = mutation.withLock {
        val snapshot = mutable.value.snapshot ?: return@withLock false
        mutable.value = mutable.value.copy(saving = true, error = null)
        try {
            if (!snapshot.onboarded) onboarding.complete()
            savedState["scope"] = scope.name
            mutable.value = mutable.value.copy(snapshot = snapshot.copy(onboarded = true), scope = scope, saving = false)
            true
        } catch (cancelled: CancellationException) {
            mutable.value = mutable.value.copy(saving = false)
            throw cancelled
        } catch (_: Exception) {
            mutable.value = mutable.value.copy(saving = false, error = "save_failed")
            false
        }
    }

    suspend fun changeLanguage(value: AppLanguage) = mutation.withLock {
        val snapshot = mutable.value.snapshot ?: return@withLock
        mutable.value = mutable.value.copy(saving = true, error = null)
        try {
            language.save(value)
            mutable.value = mutable.value.copy(snapshot = snapshot.copy(language = value), saving = false)
        } catch (cancelled: CancellationException) {
            mutable.value = mutable.value.copy(saving = false)
            throw cancelled
        } catch (_: Exception) { mutable.value = mutable.value.copy(saving = false, error = "save_failed") }
    }
}
