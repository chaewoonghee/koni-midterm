package com.koni.core

import java.time.Instant
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class QuizRulesTest {
    private val signs = List(100) { Sign("s$it", "단어$it", if (it < 5) "food" else "shops", false, "", "photo.jpg", true,
        mapOf(AppLanguage.EN to SignTranslation("Same meaning", "Context", "Tip")), quiz = "여행 중 [빈칸]을 찾았어요.") }
    private val catalog = SignCatalog(signs, signs.take(7).map { it.id }, emptyMap())
    private fun progress(n: Int) = signs.take(n).associate { it.id to ReviewProgress(1, Instant.EPOCH, Rating.KNOWN, 1) }
    private fun rules(seed: Int = 10): QuizRules { val random = Random(seed); return QuizRules(RandomSource { random.nextInt(it) }, IdSource { "quiz-$seed" }) }

    @Test fun learnedPoolBoundaryAndQuestionLimit() {
        for (n in listOf(0, 1, 2, 9, 10, 100)) {
            val session = rules().start(catalog, progress(n))
            if (n < 2) assertNull(session) else assertEquals(minOf(10, n), session!!.questions.size)
        }
        val missing = catalog.copy(signs = signs.map { if (it.id == "s1") it.copy(quiz = "") else it })
        assertNull(rules().start(missing, progress(2)))
    }
    @Test fun seededQuestionsHaveUniqueLearnedOptionsAndPreferSameCategory() {
        assertEquals(rules().start(catalog, progress(100)), rules().start(catalog, progress(100)))
        repeat(100) { seed ->
            val s = rules(seed).start(catalog, progress(100))!!
            assertEquals(s.questions.size, s.questions.map { it.signId }.toSet().size)
            s.questions.forEach { q ->
                assertTrue(q.options.size in 2..4)
                assertEquals(q.options.size, q.options.toSet().size)
                assertEquals(1, q.options.count { it == q.signId })
                val category = signs.first { it.id == q.signId }.category
                assertTrue(q.options.all { id -> signs.first { it.id == id }.category == category })
            }
        }
    }
    @Test fun duplicateKoreanWordsCannotAppearAsTwoDifferentChoices() {
        val duplicates = catalog.copy(signs = signs.map { if (it.id == "s1") it.copy(ko = "단어0") else it })
        assertNull(rules().start(duplicates, progress(2)))
        rules().start(duplicates, progress(10))!!.questions.forEach { q ->
            assertEquals(q.options.size, q.options.map { id -> duplicates.signs.first { it.id == id }.ko }.toSet().size)
        }
    }
    @Test fun answerLocksAndNextRequiresAnswerAndJudgesById() {
        val r = rules(); val initial = r.start(catalog, progress(2))!!
        assertEquals(initial, r.advance(initial))
        assertEquals(initial, r.answer(initial, "retired"))
        val answered = r.answer(initial, initial.questions[0].signId)
        assertEquals(1, answered.correct)
        assertEquals(answered, r.answer(answered, initial.questions[0].options.first()))
        val next = r.advance(answered)
        assertEquals(1, next.index)
        val wrong = next.questions[1].options.first { it != next.questions[1].signId }
        val result = r.advance(r.answer(next, wrong))
        assertEquals(QuizStatus.RESULT, result.status)
        assertEquals(1, result.correct)
        val retry = r.retryWrong(result, catalog, progress(2))!!
        assertEquals(listOf(next.questions[1].signId), retry.questions.map { it.signId })
        val perfect = r.advance(r.answer(retry, retry.questions[0].signId))
        assertNull(r.retryWrong(perfect, catalog, progress(2)))
    }
    @Test fun retiredAnswersOrOptionsInvalidateOnlyQuizAndBlankIsNotAWord() {
        val r = rules(); val progress = progress(100); val s = r.start(catalog, progress)!!
        assertEquals(s, r.reconcile(s, catalog))
        val removed = s.questions.first().options.last()
        assertNull(r.reconcile(s, catalog.copy(signs = signs.filter { it.id != removed }, dailyIds = signs.filter { it.id != removed }.take(7).map { it.id })))
        val sentence = QuizSentence.parse("직원에게 [빈칸] 위치를 물었어요.")!!
        assertEquals("직원에게 ", sentence.before)
        assertEquals(" 위치를 물었어요.", sentence.after)
        assertNull(QuizSentence.parse("빈칸 표시 없음"))
        assertNull(QuizSentence.parse("[빈칸] [빈칸]"))
        assertEquals(100, progress.size)
    }
}
