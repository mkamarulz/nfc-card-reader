package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.DarkThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nfc_reader_settings"
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val VIBRATE_ON_SCAN = booleanPreferencesKey("vibrate_on_scan")
        val SOUND_ON_SCAN = booleanPreferencesKey("sound_on_scan")
        val DEMO_MODE = booleanPreferencesKey("demo_mode_enabled")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val mode = prefs[Keys.DARK_MODE]?.let { name ->
            runCatching { DarkThemeMode.valueOf(name) }.getOrNull()
        } ?: DarkThemeMode.DARK
        AppSettings(
            darkThemeMode = mode,
            vibrateOnScan = prefs[Keys.VIBRATE_ON_SCAN] ?: true,
            soundOnScan = prefs[Keys.SOUND_ON_SCAN] ?: true,
            demoModeEnabled = prefs[Keys.DEMO_MODE] ?: false
        )
    }

    suspend fun setDarkThemeMode(mode: DarkThemeMode) {
        context.settingsDataStore.edit { it[Keys.DARK_MODE] = mode.name }
    }

    suspend fun setVibrateOnScan(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VIBRATE_ON_SCAN] = enabled }
    }

    suspend fun setSoundOnScan(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SOUND_ON_SCAN] = enabled }
    }

    suspend fun setDemoModeEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DEMO_MODE] = enabled }
    }
}
