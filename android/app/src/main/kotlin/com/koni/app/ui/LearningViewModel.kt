package com.koni.app.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koni.core.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LearningUiState(
    val catalog: SignCatalog? = null, val stored: StoredLearning? = null,
    val showLesson: Boolean = false, val saving: Boolean = false, val error: String? = null,
    val resumeChoice: SignScope? = null,
)

class LearningViewModel(
    private val store: LearningStore, private val rules: LearningRules, private val commands: PrepareLearningCommit,
    private val catalog: CatalogPort, private val main: CoroutineDispatcher, private val savedState: SavedStateHandle,
) : ViewModel() {
    private enum class Presentation { LESSON, PICKER, KEEP }
    private val mutable = MutableStateFlow(LearningUiState(showLesson = savedState["lesson"] ?: false))
    val state = mutable.asStateFlow()
    private var pending: LearningCommit? = null
    private var opening: SignScope? = null
    private var observing: Job? = null
    private var presentation = Presentation.LESSON
    private var initializing = true
    private var isForeground = true
    private var leaveRequested = false
    init { reload() }
    fun reload() {
        if (pending != null) return
        observing?.cancel()
        initializing = true
        mutable.value = mutable.value.copy(error = null, saving = true)
        observing = viewModelScope.launch(main) {
            try {
                val data = catalog.load()
                mutable.value = mutable.value.copy(catalog = data)
                val restored = restoreCatalog(store.snapshot(), data)
                initializing = false
                mutable.value = mutable.value.copy(catalog = data, stored = restored, saving = false,
                    showLesson = mutable.value.showLesson && restored.learning.session != null)
                opening?.let { scope -> opening = null; open(scope) } ?: settleLifecycle()
                store.observe().collect { snapshot ->
                    val current = mutable.value
                    if (!current.saving && pending == null && snapshot.learning.revision >= (current.stored?.learning?.revision ?: -1)) {
                        mutable.value = current.copy(stored = snapshot,
                            showLesson = current.showLesson && snapshot.learning.session != null)
                        opening?.let { scope -> opening = null; open(scope) }
                        settleLifecycle()
                    }
                }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (failure: LearningReadFailed) {
                initializing = false
                mutable.value = mutable.value.copy(saving = false,
                    error = if (failure.error == StorageError.CORRUPT) "corrupt_learning" else "load_failed")
            } catch (_: Exception) { initializing = false; mutable.value = mutable.value.copy(saving = false, error = "load_failed") }
        }
    }
    fun recoverCorruptLearning() {
        if (mutable.value.saving || mutable.value.error != "corrupt_learning") return
        mutable.value = mutable.value.copy(saving = true)
        viewModelScope.launch(main) {
            try {
                store.recoverReset()
                reload()
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) {
                mutable.value = mutable.value.copy(saving = false, error = "load_failed")
            }
        }
    }
    private suspend fun restoreCatalog(initial: StoredLearning, data: SignCatalog): StoredLearning {
        var before = initial
        repeat(3) {
            val restored = rules.expand(before.learning, data)
            if (restored == before.learning) return before
            when (store.commit(commands.change(before, before.copy(learning = restored)))) {
                is CommitResult.Applied, is CommitResult.AlreadyApplied -> return store.snapshot()
                CommitResult.Conflict -> before = store.snapshot()
                else -> throw LearningReadFailed(StorageError.UNAVAILABLE)
            }
        }
        throw LearningReadFailed(StorageError.UNAVAILABLE)
    }
    fun picker() {
        leaveRequested = true
        if (mutable.value.saving || pending != null) return
        leaveLesson()
    }
    private fun hidePicker() {
        savedState["lesson"] = false
        opening = null
        leaveRequested = false
        mutable.value = mutable.value.copy(showLesson = false, resumeChoice = null)
    }
    private fun leaveLesson() {
        val before = mutable.value.stored
        if (before?.learning?.session?.status == SessionStatus.ACTIVE) {
            change(expected = before, destination = Presentation.PICKER) { state, _ -> state.copy(learning = rules.pause(state.learning)) }
        } else hidePicker()
    }
    fun background() { isForeground = false; settleLifecycle() }
    fun foreground() { isForeground = true; settleLifecycle() }
    private fun settleLifecycle() {
        if (initializing || mutable.value.saving || pending != null || mutable.value.error != null) return
        if (leaveRequested) { leaveLesson(); return }
        if (!mutable.value.showLesson) return
        val before = mutable.value.stored ?: return
        when {
            !isForeground && before.learning.session?.status == SessionStatus.ACTIVE ->
                change(expected = before, destination = Presentation.KEEP) { state, _ -> state.copy(learning = rules.pause(state.learning)) }
            isForeground && before.learning.session?.status == SessionStatus.PAUSED ->
                change(expected = before, destination = Presentation.KEEP) { state, data -> state.copy(learning = rules.resume(state.learning, data)) }
        }
    }
    fun dismissResume() { mutable.value = mutable.value.copy(resumeChoice = null) }
    fun open(scope: SignScope) {
        if (initializing || mutable.value.catalog == null || mutable.value.stored == null) { leaveRequested = false; opening = scope; return }
        if (mutable.value.saving || pending != null) return
        leaveRequested = false
        val session = mutable.value.stored?.learning?.session
        if (session != null && session.cursor > 0 && session.status in listOf(SessionStatus.ACTIVE, SessionStatus.PAUSED)) {
            mutable.value = mutable.value.copy(resumeChoice = scope)
        } else start(scope, restart = false)
    }
    fun resume() {
        if (mutable.value.resumeChoice == null) return
        change { before, data -> before.copy(learning = rules.resume(before.learning, data)) }
    }
    fun restart() {
        val scope = mutable.value.resumeChoice ?: return
        start(scope, restart = true)
    }
    private fun start(scope: SignScope, restart: Boolean) = change { before, data ->
        before.copy(selectedScope = scope, learning = if (restart) rules.restart(before.learning, data, scope) else rules.start(before.learning, data, scope))
    }
    fun nextRound() {
        val session = mutable.value.stored?.learning?.session ?: return
        if (session.status == SessionStatus.RESULT) start(session.scope, restart = false)
    }
    fun rate(target: LearningTarget, rating: Rating) {
        if (mutable.value.stored?.learning?.let { runCatching { it.target() }.getOrNull() } != target) return
        change(target) { before, _ -> before.copy(learning = rules.rate(before.learning, target, rating)) }
    }
    fun skip(target: LearningTarget) {
        if (mutable.value.stored?.learning?.let { runCatching { it.target() }.getOrNull() } != target) return
        change(target) { before, _ -> before.copy(learning = rules.skip(before.learning)) }
    }
    fun undo() = change(expected = mutable.value.stored) { before, _ -> before.copy(learning = rules.undo(before.learning)) }
    private fun change(target: LearningTarget? = null, expected: StoredLearning? = null, destination: Presentation = Presentation.LESSON,
        transition: (StoredLearning, SignCatalog) -> StoredLearning) {
        if (mutable.value.saving || pending != null) return
        val data = mutable.value.catalog ?: return
        presentation = destination
        mutable.value = mutable.value.copy(saving = true, error = null)
        viewModelScope.launch(main) {
            try {
                val before = store.snapshot()
                if ((target != null && runCatching { before.learning.target() }.getOrNull() != target) ||
                    (expected != null && (expected.epoch != before.epoch || expected.learning.revision != before.learning.revision))) {
                    leaveRequested = false
                    mutable.value = mutable.value.copy(stored = before, saving = false, error = "conflict")
                    return@launch
                }
                val updated = transition(before, data)
                if (updated == before) publish(before, destination)
                else {
                    pending = commands.change(before, updated)
                    executePending()
                }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { mutable.value = mutable.value.copy(saving = false, error = "save_failed") }
        }
    }
    private fun publish(snapshot: StoredLearning, destination: Presentation) {
        val show = when (destination) { Presentation.LESSON -> snapshot.learning.session != null; Presentation.PICKER -> false; Presentation.KEEP -> mutable.value.showLesson }
        savedState["lesson"] = show
        if (destination == Presentation.PICKER) leaveRequested = false
        mutable.value = mutable.value.copy(stored = snapshot, saving = false, showLesson = show, resumeChoice = null, error = null)
        settleLifecycle()
    }
    private suspend fun executePending() {
        val command = pending ?: return
        when (store.commit(command)) {
            is CommitResult.Applied, is CommitResult.AlreadyApplied -> {
                val snapshot = store.snapshot()
                pending = null
                publish(snapshot, presentation)
            }
            CommitResult.Conflict, CommitResult.InvalidCommand -> {
                val snapshot = store.snapshot()
                pending = null
                leaveRequested = false
                mutable.value = mutable.value.copy(stored = snapshot, saving = false, error = "conflict")
            }
            is CommitResult.Failed -> mutable.value = mutable.value.copy(saving = false, error = "save_failed")
        }
    }
    fun retry() {
        if (mutable.value.saving) return
        if (pending == null) { reload(); return }
        mutable.value = mutable.value.copy(saving = true, error = null)
        viewModelScope.launch(main) {
            try { executePending()
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { mutable.value = mutable.value.copy(saving = false, error = "save_failed") }
        }
    }
    fun cancelFailed() {
        if (mutable.value.saving) return
        mutable.value = mutable.value.copy(saving = true)
        viewModelScope.launch(main) {
            try {
                val snapshot = store.snapshot()
                pending = null
                leaveRequested = false
                mutable.value = mutable.value.copy(stored = snapshot, saving = false, error = null)
                settleLifecycle()
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) { mutable.value = mutable.value.copy(saving = false, error = "load_failed") }
        }
    }

    fun setRatingLayout(layout: RatingLayout) = change { before, _ -> before.copy(ratingLayout = layout) }

    suspend fun resetLearning(): Boolean {
        if (mutable.value.saving || pending != null) return false
        mutable.value = mutable.value.copy(saving = true, error = null)
        return try {
            repeat(5) {
                val before = store.snapshot()
                val command = commands.reset(before)
                when (store.commit(command)) {
                    is CommitResult.Applied, is CommitResult.AlreadyApplied -> {
                        val after = store.snapshot()
                        leaveRequested = false
                        opening = null
                        pending = null
                        presentation = Presentation.PICKER
                        publish(after, Presentation.PICKER)
                        return true
                    }
                    CommitResult.Conflict -> Unit
                    CommitResult.InvalidCommand, is CommitResult.Failed -> {
                        // A store may commit and then lose the acknowledgement. Never issue
                        // a second reset epoch when the first transaction actually succeeded.
                        val observed = store.snapshot()
                        if (observed == command.updated) {
                            leaveRequested = false
                            opening = null
                            pending = null
                            presentation = Presentation.PICKER
                            publish(observed, Presentation.PICKER)
                            return true
                        }
                        mutable.value = mutable.value.copy(saving = false, error = "save_failed")
                        return false
                    }
                }
            }
            mutable.value = mutable.value.copy(saving = false, error = "conflict")
            false
        } catch (cancelled: CancellationException) {
            mutable.value = mutable.value.copy(saving = false)
            throw cancelled
        } catch (_: Exception) {
            mutable.value = mutable.value.copy(saving = false, error = "save_failed")
            false
        }
    }
}
