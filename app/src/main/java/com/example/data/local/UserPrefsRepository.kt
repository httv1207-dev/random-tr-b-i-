package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "tra_bai_prefs")

class UserPrefsRepository(private val context: Context) {
    private val selectedSubjectKey = stringPreferencesKey("selected_subject")
    private val selectedModeKey = stringPreferencesKey("selected_mode")

    val selectedSubject: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[selectedSubjectKey] ?: "Chung"
    }

    val selectedMode: Flow<PickMode> = context.dataStore.data.map { prefs ->
        PickMode.fromDb(prefs[selectedModeKey] ?: PickMode.CAMERA_FAIR.dbValue)
    }

    suspend fun setSubject(subject: String) {
        context.dataStore.edit { prefs ->
            prefs[selectedSubjectKey] = subject
        }
    }

    suspend fun setMode(mode: PickMode) {
        context.dataStore.edit { prefs ->
            prefs[selectedModeKey] = mode.dbValue
        }
    }
}
