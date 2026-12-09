package com.koni.core

/** A saved lesson-photo scene. Nearby search results are intentionally not represented here. */
data class NotebookPlace(val placeId: String, val signId: String, val visited: Boolean, val updatedAt: Long)

interface TravelNotebookPort {
    suspend fun list(): List<NotebookPlace>
    suspend fun save(placeId: String, signId: String)
    suspend fun setVisited(placeId: String, visited: Boolean)
    suspend fun remove(placeId: String)
}

class SaveNotebookPlace(private val notebook: TravelNotebookPort) {
    suspend operator fun invoke(sign: Sign) {
        require(sign.id.isNotBlank() && sign.imagePath.isNotBlank())
        notebook.save(sign.imagePath, sign.id)
    }
}
