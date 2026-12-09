package com.koni.adapters

import com.koni.core.*
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

internal object QuizCodec {
    fun encode(session: QuizSession): String = JSONObject().put("version", 1).put("id", session.id)
        .put("index", session.index).put("status", session.status.name)
        .put("questions", JSONArray().also { array -> session.questions.forEach { array.put(JSONObject().put("id", it.signId).put("options", JSONArray(it.options))) } })
        .put("answers", JSONArray().also { array -> session.answers.forEach { array.put(JSONObject().put("id", it.signId).put("choice", it.choice)) } }).toString()
    fun decode(payload: String): QuizSession {
        val value = JSONObject(payload); require(value.getInt("version") == 1)
        val questions = value.getJSONArray("questions"); val answers = value.getJSONArray("answers")
        require(questions.length() in 1..10 && answers.length() <= questions.length())
        return QuizSession(value.getString("id"), List(questions.length()) { i ->
            val q = questions.getJSONObject(i); val options = q.getJSONArray("options"); require(options.length() in 2..4)
            QuizQuestion(q.getString("id"), List(options.length()) { options.getString(it) })
        }, value.getInt("index"), List(answers.length()) { i -> answers.getJSONObject(i).let { QuizAnswer(it.getString("id"), it.getString("choice")) } }, QuizStatus.valueOf(value.getString("status")))
    }
    fun hash(command: QuizCommit): String {
        val text = JSONObject().put("epoch", command.expectedEpoch).put("revision", command.expectedRevision)
            .put("learningRevision", command.expectedLearningRevision ?: JSONObject.NULL)
            .put("newRevision", command.updated.revision).put("session", command.updated.session?.let(::encode) ?: JSONObject.NULL).toString()
        return MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
