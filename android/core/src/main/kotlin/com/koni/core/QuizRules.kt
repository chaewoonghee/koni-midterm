package com.koni.core

enum class QuizStatus { ACTIVE, RESULT }
data class QuizQuestion(val signId: String, val options: List<String>) {
    init { require(signId.isNotBlank() && options.size in 2..4 && options.toSet().size == options.size && signId in options && options.all { it.isNotBlank() }) }
}
data class QuizAnswer(val signId: String, val choice: String)
data class QuizSession(val id: String, val questions: List<QuizQuestion>, val index: Int = 0,
    val answers: List<QuizAnswer> = emptyList(), val status: QuizStatus = QuizStatus.ACTIVE) {
    init {
        require(id.isNotBlank() && questions.size in 1..10 && questions.map { it.signId }.toSet().size == questions.size)
        require(index in questions.indices && answers.size <= questions.size)
        require(answers.withIndex().all { (i, a) -> a.signId == questions[i].signId && a.choice in questions[i].options })
        require(if (status == QuizStatus.RESULT) index == questions.lastIndex && answers.size == questions.size
            else answers.size == index || answers.size == index + 1)
    }
    val correct get() = answers.count { it.signId == it.choice }
    val wrongIds get() = answers.filter { it.signId != it.choice }.map { it.signId }
    fun detached() = copy(questions = questions.map { it.copy(options = it.options.toList()) }, answers = answers.toList())
}
data class QuizSentence(val before: String, val after: String) {
    companion object {
        fun parse(value: String): QuizSentence? {
            val parts = value.split("[빈칸]")
            return if (parts.size == 2) QuizSentence(parts[0], parts[1]) else null
        }
    }
}

/** IDs and option order are persisted once; rendering in another language never reshuffles. */
class QuizRules(private val random: RandomSource, private val ids: IdSource) {
    fun pool(catalog: SignCatalog, progress: Map<String, ReviewProgress>): List<Sign> = catalog.signs
        .filter { (progress[it.id]?.count ?: 0) > 0 && QuizSentence.parse(it.quiz) != null }.distinctBy { it.ko }
    private fun <T> shuffled(values: List<T>): List<T> = values.toMutableList().also { items ->
        for (i in items.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            require(j in 0..i)
            val previous = items[i]; items[i] = items[j]; items[j] = previous
        }
    }
    fun start(catalog: SignCatalog, progress: Map<String, ReviewProgress>, only: Set<String>? = null): QuizSession? {
        val pool = pool(catalog, progress)
        if (pool.size < 2) return null
        val selected = shuffled(pool.filter { only == null || it.id in only }).take(10)
        if (selected.isEmpty()) return null
        return QuizSession(ids.nextId(), selected.map { sign ->
            val others = pool.filter { it.id != sign.id && it.ko != sign.ko }
            val near = shuffled(others.filter { it.category == sign.category })
            val rest = shuffled(others.filter { it.category != sign.category })
            QuizQuestion(sign.id, shuffled(listOf(sign) + (near + rest).take(3)).map { it.id })
        })
    }
    fun answer(session: QuizSession, choice: String): QuizSession {
        if (session.status != QuizStatus.ACTIVE || session.answers.size != session.index) return session
        val question = session.questions[session.index]
        if (choice !in question.options) return session
        return session.copy(answers = session.answers + QuizAnswer(question.signId, choice))
    }
    fun advance(session: QuizSession): QuizSession {
        if (session.status != QuizStatus.ACTIVE || session.answers.size != session.index + 1) return session
        return if (session.index == session.questions.lastIndex) session.copy(status = QuizStatus.RESULT) else session.copy(index = session.index + 1)
    }
    fun retryWrong(session: QuizSession, catalog: SignCatalog, progress: Map<String, ReviewProgress>): QuizSession? =
        if (session.status == QuizStatus.RESULT && session.wrongIds.isNotEmpty()) start(catalog, progress, session.wrongIds.toSet()) else null
    fun reconcile(session: QuizSession?, catalog: SignCatalog): QuizSession? {
        val signs = catalog.signs.associateBy { it.id }
        return session?.takeIf { s -> s.questions.all { q ->
            QuizSentence.parse(signs[q.signId]?.quiz ?: "") != null && q.options.all { it in signs } &&
                q.options.map { signs.getValue(it).ko }.toSet().size == q.options.size
        } }
    }
}
