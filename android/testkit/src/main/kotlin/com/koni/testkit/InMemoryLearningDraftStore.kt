package com.koni.testkit

import com.koni.core.DraftWrite
import com.koni.core.LearningDraftStore
import com.koni.core.LearningSnapshot
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Test simulation only; deliberately not wired into the Android application. */
class InMemoryLearningDraftStore(initial: LearningSnapshot = LearningSnapshot()) : LearningDraftStore {
    private val mutex = Mutex()
    private var snapshot = initial.detached()
    var failNextWrite = false
    override suspend fun read(): LearningSnapshot = mutex.withLock { snapshot.detached() }
    override suspend fun replace(expectedRevision: Long, updated: LearningSnapshot): DraftWrite = mutex.withLock {
        if (expectedRevision != snapshot.revision) return@withLock DraftWrite.CONFLICT
        require(updated.revision > expectedRevision)
        if (failNextWrite) { failNextWrite = false; return@withLock DraftWrite.FAILED }
        snapshot = updated.detached()
        DraftWrite.APPLIED
    }
}

private fun LearningSnapshot.detached(): LearningSnapshot = copy(
    progress = progress.toMap(),
    session = session?.let { it.copy(ids = it.ids.toList(), answers = it.answers.toList(), excluded = it.excluded.toSet()) },
)
