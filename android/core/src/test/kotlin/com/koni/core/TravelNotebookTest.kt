package com.koni.core

import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows

class TravelNotebookTest {
    @Test fun saveUsesOneStableSceneKeyAndRejectsBlankIds() = runTest {
        val fake = FakeNotebook(); val useCase = SaveNotebookPlace(fake)
        val sign = Sign("pharmacy", "약국", "places", false, "yakguk", "photo.jpg", false, mapOf(AppLanguage.EN to SignTranslation("pharmacy", "", "")))
        useCase(sign); useCase(sign)
        assertEquals(listOf(NotebookPlace("photo.jpg", "pharmacy", false, 2)), fake.list())
        assertThrows(IllegalArgumentException::class.java) { kotlinx.coroutines.runBlocking { useCase(sign.copy(imagePath = " ")) } }
    }
    private class FakeNotebook : TravelNotebookPort {
        private val rows = linkedMapOf<String, NotebookPlace>(); private var tick = 0L
        override suspend fun list() = rows.values.sortedByDescending { it.updatedAt }
        override suspend fun save(placeId: String, signId: String) { rows[placeId] = NotebookPlace(placeId, signId, rows[placeId]?.visited ?: false, ++tick) }
        override suspend fun setVisited(placeId: String, visited: Boolean) { rows[placeId]?.let { rows[placeId] = it.copy(visited = visited, updatedAt = ++tick) } }
        override suspend fun remove(placeId: String) { rows.remove(placeId) }
    }
}
