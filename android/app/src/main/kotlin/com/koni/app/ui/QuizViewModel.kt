package com.koni.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.koni.core.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class QuizUiState(val catalog: SignCatalog? = null, val stored: StoredQuiz? = null,
    val eligible: Int = 0, val saving: Boolean = false, val error: String? = null, val recovered: Boolean = false)

class QuizViewModel(private val store: QuizStore, private val learning: LearningStore, private val catalog: CatalogPort,
    private val rules: QuizRules, private val commands: PrepareQuizCommit, private val main: CoroutineDispatcher) : ViewModel() {
    private val mutable = MutableStateFlow(QuizUiState())
    val state = mutable.asStateFlow()
    private var pending: QuizCommit? = null
    init { reload() }
    fun reload() {
        if (mutable.value.saving || pending != null) return
        mutable.value = mutable.value.copy(saving = true, error = null)
        viewModelScope.launch(main) { attempt {
            val data = catalog.load()
            var snapshot = store.snapshot()
            var recovered = snapshot.recovered
            if (rules.reconcile(snapshot.session, data) != snapshot.session) {
                when (store.commit(commands.change(snapshot, null))) {
                    is CommitResult.Applied, is CommitResult.AlreadyApplied -> { snapshot = store.snapshot(); recovered = true }
                    else -> { mutable.value = mutable.value.copy(saving = false, error = "conflict"); return@attempt }
                }
            }
            mutable.value = QuizUiState(data, snapshot, rules.pool(data, learning.snapshot().learning.progress).size, recovered = recovered)
        } }
    }
    fun start() = change(newSet = true) { _, data, progress -> rules.start(data, progress) }
    fun retryWrong() = change(newSet = true) { session, data, progress -> session?.let { rules.retryWrong(it, data, progress) } }
    fun answer(choice: String, target: QuizTarget? = mutable.value.stored?.target()) {
        if (target == null || target != mutable.value.stored?.target()) return
        change(target = target) { session, _, _ -> session?.let { rules.answer(it, choice) } }
    }
    fun next(target: QuizTarget? = mutable.value.stored?.target()) {
        if (target == null || target != mutable.value.stored?.target()) return
        change(target = target) { session, _, _ -> session?.let(rules::advance) }
    }
    private fun change(target: QuizTarget? = null, newSet: Boolean = false,
        transition: (QuizSession?, SignCatalog, Map<String, ReviewProgress>) -> QuizSession?) {
        val current = mutable.value
        val shown = current.stored ?: return
        val data = current.catalog ?: return
        if (current.saving || current.error != null || pending != null) return
        mutable.value = current.copy(saving = true)
        viewModelScope.launch(main) { attempt {
            val before = store.snapshot(); val learned = learning.snapshot()
            if (before.epoch != shown.epoch || before.revision != shown.revision || (target != null && before.target() != target)) {
                mutable.value = mutable.value.copy(stored = before, eligible = rules.pool(data, learned.learning.progress).size,
                    saving = false, error = "conflict"); return@attempt
            }
            val next = transition(before.session, data, learned.learning.progress)
            if (next == null || next == before.session) { mutable.value = mutable.value.copy(saving = false); return@attempt }
            pending = commands.change(before, next, if (newSet) learned.learning.revision else null)
            executePending()
        } }
    }
    private suspend fun executePending() {
        val command = pending ?: return
        when (store.commit(command)) {
            is CommitResult.Applied, is CommitResult.AlreadyApplied -> {
                val saved = store.snapshot(); val eligible = currentEligible(); pending = null
                mutable.value = mutable.value.copy(stored = saved, eligible = eligible, saving = false, error = null, recovered = false)
            }
            CommitResult.Conflict, CommitResult.InvalidCommand -> {
                val saved = store.snapshot(); val eligible = currentEligible(); pending = null
                mutable.value = mutable.value.copy(stored = saved, eligible = eligible, saving = false, error = "conflict")
            }
            is CommitResult.Failed -> mutable.value = mutable.value.copy(saving = false, error = "save_failed")
        }
    }
    fun retry() {
        if (mutable.value.saving) return
        if (pending == null) { reload(); return }
        mutable.value = mutable.value.copy(saving = true, error = null)
        viewModelScope.launch(main) { attempt { executePending() } }
    }
    fun cancelFailed() {
        if (mutable.value.saving) return
        mutable.value = mutable.value.copy(saving = true)
        viewModelScope.launch(main) { attempt {
            val saved = store.snapshot(); val eligible = currentEligible(); pending = null
            mutable.value = mutable.value.copy(stored = saved, eligible = eligible, saving = false, error = null)
        } }
    }
    private suspend fun currentEligible(): Int = mutable.value.catalog?.let { rules.pool(it, learning.snapshot().learning.progress).size } ?: 0
    private suspend fun attempt(action: suspend () -> Unit) {
        try { action() }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { mutable.value = mutable.value.copy(saving = false, error = "save_failed") }
    }
}
