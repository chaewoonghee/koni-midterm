package com.koni.adapters

import com.koni.core.*
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.security.MessageDigest

/** Versioned, deterministic payload representation; stores exact instants, not millisecond rounding. */
internal object LearningCodec {
    fun payloadHash(command: LearningCommit): String = MessageDigest.getInstance("SHA-256")
        .digest(payload(command).toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    private fun progress(value: ReviewProgress): JSONObject = JSONObject().put("streak", value.streak)
        .put("next", value.next.toString()).put("last", value.last.name).put("count", value.count)
    private fun progress(value: JSONObject): ReviewProgress = ReviewProgress(value.getInt("streak"),
        Instant.parse(value.getString("next")), Rating.valueOf(value.getString("last")), value.getLong("count"))
    fun undo(value: UndoSnapshot): String = JSONObject().put("version", 1).put("id", value.signId)
        .put("cursor", value.cursor).put("previous", value.previous?.let(::progress) ?: JSONObject.NULL).toString()
    fun undo(value: String): UndoSnapshot = JSONObject(value).let {
        require(it.getInt("version") == 1) { "Unsupported undo codec" }
        UndoSnapshot(it.getString("id"), if (it.isNull("previous")) null else progress(it.getJSONObject("previous")), it.getInt("cursor"))
    }
    fun payload(command: LearningCommit): String {
        val state = command.updated
        val snapshot = state.learning
        val progress = JSONArray()
        snapshot.progress.toSortedMap().forEach { (id, value) -> progress.put(JSONObject().put("id", id).put("value", progress(value))) }
        val session = snapshot.session?.let { value ->
            val answers = JSONArray()
            value.answers.forEach { answers.put(JSONObject().put("id", it.signId).put("rating", it.rating.name)) }
            JSONObject().put("id", value.id).put("scope", value.scope.name).put("mode", value.mode.name)
                .put("ids", JSONArray(value.ids)).put("cursor", value.cursor).put("answers", answers)
                .put("excluded", JSONArray(value.excluded.sorted())).put("undo", value.undo?.let(::undo) ?: JSONObject.NULL)
                .put("status", value.status.name)
        }
        return JSONObject().put("version", 1).put("epoch", command.expectedEpoch).put("revision", command.expectedRevision)
            .put("session", command.expectedSessionId ?: JSONObject.NULL).put("reset", command.reset)
            .put("newEpoch", state.epoch).put("newRevision", snapshot.revision).put("onboarded", state.onboarded)
            .put("scope", state.selectedScope.name).put("layout", state.ratingLayout.name).put("progress", progress)
            .put("learningSession", session ?: JSONObject.NULL).toString()
    }
}
