package com.techpalle.rythm.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.techpalle.rythm.ui.library.LibraryTab
import com.techpalle.rythm.ui.library.SortChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sortDataStore: DataStore<Preferences> by preferencesDataStore(name = "sort_prefs")

/**
 * Persists each Library tab's sort choice (key + direction) in Preferences
 * DataStore. Unknown or missing values fall back to [SortChoice.defaultFor].
 */
class SortPreferences(context: Context) {
    private val dataStore = context.applicationContext.sortDataStore

    fun observe(): Flow<Map<LibraryTab, SortChoice>> = dataStore.data.map { prefs ->
        LibraryTab.entries.associateWith { tab ->
            val key = prefs[keyKey(tab)] ?: SortChoice.defaultFor(tab).key
            val ascending = prefs[ascendingKey(tab)] ?: true
            SortChoice(key = key, ascending = ascending)
        }
    }

    suspend fun save(tab: LibraryTab, choice: SortChoice) {
        dataStore.edit { prefs ->
            prefs[keyKey(tab)] = choice.key
            prefs[ascendingKey(tab)] = choice.ascending
        }
    }

    private fun keyKey(tab: LibraryTab) = stringPreferencesKey("sort_${tab.name.lowercase()}_key")

    private fun ascendingKey(tab: LibraryTab) = booleanPreferencesKey("sort_${tab.name.lowercase()}_asc")
}
