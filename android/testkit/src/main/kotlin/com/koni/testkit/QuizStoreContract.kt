package com.koni.testkit

import com.koni.core.*

/** Shared contract runs against the fake and the durable Android implementation. */
class QuizStoreContract(private val store: QuizStore, private val learning: LearningStore, private val fail: (CommitFault) -> Unit) {
    suspend fun verify() {
        val learningBefore = learning.snapshot()
        val ids = SequenceIdSource("quiz-contract")
        val prepare = PrepareQuizCommit(ids)
        val session = QuizSession("q", listOf(QuizQuestion("a", listOf("a", "b")), QuizQuestion("b", listOf("b", "a"))))
        val before = store.snapshot()
        val start = prepare.change(before, session, learningBefore.learning.revision)
        fail(CommitFault.BEFORE_WRITE)
        check(store.commit(start) is CommitResult.Failed)
        check(store.snapshot() == before)
        fail(CommitFault.AFTER_COMMIT)
        check(store.commit(start) is CommitResult.Failed)
        check(store.snapshot().session == session)
        check(store.commit(start) is CommitResult.AlreadyApplied)
        check(store.commit(start.copy(updated = start.updated.copy(session = null))) == CommitResult.InvalidCommand)
        check(store.commit(prepare.change(before, session)) == CommitResult.Conflict)
        val answered = session.copy(answers = listOf(QuizAnswer("a", "b")))
        check(store.commit(prepare.change(store.snapshot(), answered)) is CommitResult.Applied)
        check(store.snapshot().session!!.answers.single().choice == "b")
        check(learning.snapshot() == learningBefore)
        val stale = prepare.change(store.snapshot(), session)
        check(learning.commit(PrepareLearningCommit(ids).reset(learningBefore)) is CommitResult.Applied)
        check(store.commit(stale) == CommitResult.Conflict)
        check(store.snapshot().session == null)
        check(store.snapshot().epoch == learningBefore.epoch + 1)
    }
}
