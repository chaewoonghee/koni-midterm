package com.koni.core

import org.junit.Assert.*
import org.junit.Test

class LearningResultTest {
    @Test fun resultsCountActualAnswersAndSkippedPhotosSeparately() {
        val session = LearningSession("result", SignScope.ALL, listOf("a", "b"), LearningMode.LEARN, 2,
            listOf(LearningAnswer("a", Rating.KNOWN), LearningAnswer("b", Rating.REVIEW_AGAIN)),
            setOf("missing"), UndoSnapshot("b", null, 1), SessionStatus.RESULT)
        val result = LearningResultSummary.from(session)
        assertEquals(1, result.known); assertEquals(1, result.review); assertEquals(1, result.skipped)
        assertEquals(2, result.completed); assertTrue(result.canUndo)
    }
    @Test fun allMissingPhotosAreNotReportedAsLearnedOrWrong() {
        val session = LearningSession("missing", SignScope.ALL, emptyList(), LearningMode.LEARN,
            excluded = setOf("a", "b"), status = SessionStatus.RESULT)
        assertEquals(LearningResultSummary(0, 0, 2, 0, false), LearningResultSummary.from(session))
    }
    @Test(expected = IllegalArgumentException::class) fun activeSessionCannotBeShownAsAResult() {
        LearningResultSummary.from(LearningSession("active", SignScope.ALL, listOf("a"), LearningMode.LEARN))
    }
}
