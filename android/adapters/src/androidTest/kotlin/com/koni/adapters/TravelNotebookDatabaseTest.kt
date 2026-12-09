package com.koni.adapters

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class TravelNotebookDatabaseTest {
    @Test fun bookmarkIsUniqueVisitSurvivesResaveAndDeleteIsScoped() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "notebook-${System.nanoTime()}.db"
        val store = RoomLearningStore.open(context, Dispatchers.IO, name)
        try {
            val notebook = store.travelNotebook()
            notebook.save("scene-a", "pharmacy")
            notebook.save("scene-b", "bank")
            notebook.setVisited("scene-a", true)
            notebook.save("scene-a", "pharmacy")
            assertEquals(listOf("scene-b", "scene-a"), notebook.list().map { it.placeId })
            assertTrue(notebook.list().last().visited)
            notebook.remove("scene-a")
            assertEquals(listOf("scene-b"), notebook.list().map { it.placeId })
        } finally { store.close(); context.deleteDatabase(name) }
    }

    @Test fun reviewAndNoteRemainPrivateAndIndependentAcrossReopen() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "journal-${System.nanoTime()}.db"
        var store = RoomLearningStore.open(context, Dispatchers.IO, name)
        try {
            val journal = store.travelNotebook()
            journal.saveReview(com.koni.core.PlaceReview("unbookmarked-scene", 4, "Helpful sign", 100))
            journal.saveNote(com.koni.core.PlaceNote("unbookmarked-scene", "Bring my passport", 101))
            store.close()
            store = RoomLearningStore.open(context, Dispatchers.IO, name)
            val reopened = store.travelNotebook()
            assertEquals(com.koni.core.PlaceReview("unbookmarked-scene", 4, "Helpful sign", 100), reopened.review("unbookmarked-scene"))
            assertEquals(com.koni.core.PlaceNote("unbookmarked-scene", "Bring my passport", 101), reopened.note("unbookmarked-scene"))
            assertTrue(reopened.list().isEmpty())
            reopened.removeReview("unbookmarked-scene")
            reopened.removeNote("unbookmarked-scene")
            assertNull(reopened.review("unbookmarked-scene")); assertNull(reopened.note("unbookmarked-scene"))
        } finally { store.close(); context.deleteDatabase(name) }
    }

    @Test fun versionFourNotebookSurvivesPrivateJournalMigration() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "journal-migration-${System.nanoTime()}.db"
        var store = RoomLearningStore.open(context, Dispatchers.IO, name)
        store.travelNotebook().save("scene", "pharmacy")
        store.close()
        android.database.sqlite.SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, 0).use { db ->
            db.execSQL("DROP TABLE place_reviews"); db.execSQL("DROP TABLE place_notes")
            db.execSQL("UPDATE room_master_table SET identity_hash='90c36fbed8a9f5f40a9a2d8b9de5f9bd' WHERE id=42")
            db.version = 4
        }
        store = RoomLearningStore.open(context, Dispatchers.IO, name)
        try {
            assertEquals(listOf("scene"), store.travelNotebook().list().map { it.placeId })
            assertEquals(listOf("scene"), store.photoDatabaseForTesting().notebook().list().map { it.placeId })
            store.travelNotebook().saveNote(com.koni.core.PlaceNote("scene", "migration kept the visit", 102))
            assertEquals("migration kept the visit", store.travelNotebook().note("scene")?.text)
        } finally { store.close(); context.deleteDatabase(name) }
    }
}
