package com.koni.adapters

import android.content.Context
import com.koni.core.AppLanguage
import com.koni.core.LanguagePreferencePort
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Context.koniLanguageStore by preferencesDataStore(name = "koni_language_v2",
    produceMigrations = { listOf(SharedPreferencesMigration(it, "koni_language")) })

/** Interface language is independent of learning/onboarding resets. */
class AndroidLanguagePreference internal constructor(private val store: DataStore<Preferences>, private val io: CoroutineDispatcher) : LanguagePreferencePort {
    constructor(context: Context, io: CoroutineDispatcher) : this(context.applicationContext.koniLanguageStore, io)
    private val languageKey = stringPreferencesKey("language")
    override suspend fun saved(): String? = withContext(io) { store.data.first()[languageKey] }
    override suspend fun save(language: AppLanguage): Unit = withContext(io) {
        store.edit { it[languageKey] = language.code }
        Unit
    }
}
