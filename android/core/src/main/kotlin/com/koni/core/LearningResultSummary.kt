package com.koni.core

data class LearningResultSummary(val known: Int, val review: Int, val skipped: Int, val completed: Int, val canUndo: Boolean) {
    companion object {
        fun from(session: LearningSession): LearningResultSummary {
            require(session.status == SessionStatus.RESULT)
            return LearningResultSummary(session.answers.count { it.rating == Rating.KNOWN },
                session.answers.count { it.rating == Rating.REVIEW_AGAIN }, session.excluded.size,
                session.answers.size, session.undo != null)
        }
    }
}
