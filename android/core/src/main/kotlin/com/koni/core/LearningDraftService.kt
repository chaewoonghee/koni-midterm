package com.koni.core

enum class DraftWrite { APPLIED, CONFLICT, FAILED }
class DraftSaveFailed : IllegalStateException("Draft was not saved")
class DraftConflict : IllegalStateException("Draft changed; reload before another action")

/** Phase 3 simulation boundary; not the durable operation/receipt store of Phase 4. */
interface LearningDraftStore {
    suspend fun read(): LearningSnapshot
    suspend fun replace(expectedRevision: Long, updated: LearningSnapshot): DraftWrite
}

class LearningDraftService(private val store: LearningDraftStore, private val rules: LearningRules) {
    private suspend fun change(transition: (LearningSnapshot) -> LearningSnapshot): LearningSnapshot {
        val before = store.read()
        val after = transition(before)
        if (after == before) return before
        return when (store.replace(before.revision, after)) {
            DraftWrite.APPLIED -> after
            DraftWrite.CONFLICT -> throw DraftConflict()
            DraftWrite.FAILED -> throw DraftSaveFailed()
        }
    }
    suspend fun start(catalog: SignCatalog, scope: SignScope) = change { rules.start(it, catalog, scope) }
    suspend fun restart(catalog: SignCatalog, scope: SignScope) = change { rules.restart(it, catalog, scope) }
    suspend fun rate(target: LearningTarget, rating: Rating) = change { rules.rate(it, target, rating) }
    suspend fun undo() = change(rules::undo)
    suspend fun skip() = change(rules::skip)
    suspend fun pause() = change(rules::pause)
    suspend fun resume(catalog: SignCatalog) = change { rules.resume(it, catalog) }
}
