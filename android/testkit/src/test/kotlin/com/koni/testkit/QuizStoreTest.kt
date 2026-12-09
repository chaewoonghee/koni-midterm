package com.koni.testkit

import kotlinx.coroutines.test.runTest
import org.junit.Test

class QuizStoreTest {
    @Test fun commonAtomicContract() = runTest {
        val learning = InMemoryLearningStore()
        val quiz = InMemoryQuizStore(learning = learning)
        QuizStoreContract(quiz, learning) { quiz.fault = it }.verify()
    }
}
