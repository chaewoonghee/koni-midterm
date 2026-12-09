package com.koni.adapters

import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.koni.core.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class LanguagePreferenceTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun migrationAndReopenKeepSixLanguagesIndependentOfLearningReset() = runBlocking {
        val file = context.filesDir.resolve("datastore/phase8-language-test.preferences_pb")
        val legacy = "phase8-language-test"
        file.delete()
        context.getSharedPreferences(legacy, 0).edit().clear().putString("language", "ja").commit()
        suspend fun usePreference(test: suspend (AndroidLanguagePreference) -> Unit) {
            val job = SupervisorJob()
            val store = PreferenceDataStoreFactory.create(migrations = listOf(SharedPreferencesMigration(context, legacy)),
                scope = CoroutineScope(Dispatchers.IO + job), produceFile = { file })
            try { test(AndroidLanguagePreference(store, Dispatchers.IO)) } finally { job.cancelAndJoin() }
        }
        try {
            usePreference { preference ->
                assertEquals("ja", preference.saved())
                AppLanguage.entries.forEach { preference.save(it); assertEquals(it.code, preference.saved()) }
            }
            context.getSharedPreferences(legacy, 0).edit().putString("language", "ko").commit()
            usePreference { preference ->
                assertEquals("vi", preference.saved())
                val name = "phase8-language-reset.db"; context.deleteDatabase(name)
                RoomLearningStore.open(context, Dispatchers.IO, name).use { learning ->
                    assertTrue(learning.commit(PrepareLearningCommit(SystemIdSource()).reset(learning.snapshot())) is CommitResult.Applied)
                }
                context.deleteDatabase(name)
                assertEquals("vi", preference.saved())
            }
        } finally { file.delete(); context.getSharedPreferences(legacy, 0).edit().clear().commit() }
    }
}
