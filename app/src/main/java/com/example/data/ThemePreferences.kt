package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppThemePreference(val label: String) {
    SYSTEM("Sistem"),
    LIGHT("Terang"),
    DARK("Gelap");

    companion object {
        fun fromName(raw: String?): AppThemePreference =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "theme_prefs")

class ThemePreferencesRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("app_theme_mode")

    val themePreference: Flow<AppThemePreference> = context.themeDataStore.data.map { prefs ->
        AppThemePreference.fromName(prefs[themeKey])
    }

    suspend fun setThemePreference(preference: AppThemePreference) {
        context.themeDataStore.edit { prefs ->
            prefs[themeKey] = preference.name
        }
    }
}
