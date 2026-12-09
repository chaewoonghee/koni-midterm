package com.koni.core

data class StoredQuiz(val epoch: Long = 0, val revision: Long = 0, val session: QuizSession? = null, val recovered: Boolean = false) {
    init { require(epoch >= 0 && revision >= 0) }
    fun detached() = copy(session = session?.detached())
    fun target(): QuizTarget? = session?.let { QuizTarget(it.id, it.index, revision) }
}
data class QuizTarget(val sessionId: String, val index: Int, val revision: Long)
data class QuizCommit(val operationId: String, val expectedEpoch: Long, val expectedRevision: Long,
    val updated: StoredQuiz, val expectedLearningRevision: Long? = null) {
    fun detached() = copy(updated = updated.detached())
    fun valid() = operationId.isNotBlank() && operationId.length <= 128 && expectedEpoch >= 0 &&
        expectedRevision in 0 until Long.MAX_VALUE && updated.epoch == expectedEpoch && updated.revision == expectedRevision + 1 &&
        !updated.recovered && (expectedLearningRevision == null || expectedLearningRevision >= 0)
}
interface QuizStore {
    suspend fun snapshot(): StoredQuiz
    suspend fun commit(command: QuizCommit): CommitResult
}
class PrepareQuizCommit(private val ids: IdSource) {
    fun change(before: StoredQuiz, session: QuizSession?, learningRevision: Long? = null) = QuizCommit(ids.nextId(), before.epoch,
        before.revision, StoredQuiz(before.epoch, Math.addExact(before.revision, 1), session?.detached()), learningRevision)
}
