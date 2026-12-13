package com.umesh.quidgy.ai

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.umesh.quidgy.ui.theme.AppColorPalette
import com.umesh.quidgy.widget.WidgetTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "quidgy_settings")

enum class ThemeMode(val storageValue: String, val displayLabel: String) {
    SYSTEM("SYSTEM", "System"),
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark");

    companion object {
        fun fromStorage(raw: String?): ThemeMode =
            entries.firstOrNull { it.storageValue.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

/**
 * Persists the user's Gemini API key, model, app theme mode, color palette,
 * and default widget style locally in DataStore Preferences.
 */
class ApiKeyStore(context: Context) {

    private val appContext = context.applicationContext

    val apiKeyFlow: Flow<String> = appContext.settingsDataStore.data.map { prefs ->
        prefs[GEMINI_API_KEY].orEmpty()
    }

    val modelFlow: Flow<String> = appContext.settingsDataStore.data.map { prefs ->
        prefs[GEMINI_MODEL]?.takeIf { it.isNotBlank() } ?: WorkflowCompiler.DEFAULT_MODEL
    }

    val themeModeFlow: Flow<ThemeMode> = appContext.settingsDataStore.data.map { prefs ->
        ThemeMode.fromStorage(prefs[THEME_MODE])
    }

    val colorPaletteFlow: Flow<AppColorPalette> = appContext.settingsDataStore.data.map { prefs ->
        AppColorPalette.fromName(prefs[COLOR_PALETTE])
    }

    val defaultWidgetStyleFlow: Flow<WidgetTheme> = appContext.settingsDataStore.data.map { prefs ->
        WidgetTheme.fromName(prefs[DEFAULT_WIDGET_STYLE])
    }

    suspend fun saveApiKey(apiKey: String) {
        val trimmedKey = apiKey.trim()
        appContext.settingsDataStore.edit { prefs ->
            if (trimmedKey.isEmpty()) {
                prefs.remove(GEMINI_API_KEY)
            } else {
                prefs[GEMINI_API_KEY] = trimmedKey
            }
        }
    }

    suspend fun saveModel(model: String) {
        val trimmedModel = model.trim().ifEmpty { WorkflowCompiler.DEFAULT_MODEL }
        appContext.settingsDataStore.edit { prefs ->
            prefs[GEMINI_MODEL] = trimmedModel
        }
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[THEME_MODE] = mode.storageValue
        }
    }

    suspend fun saveColorPalette(palette: AppColorPalette) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[COLOR_PALETTE] = palette.name
        }
    }

    suspend fun saveDefaultWidgetStyle(style: WidgetTheme) {
        appContext.settingsDataStore.edit { prefs ->
            prefs[DEFAULT_WIDGET_STYLE] = style.name
        }
    }

    suspend fun saveSettings(apiKey: String, model: String) {
        saveApiKey(apiKey)
        saveModel(model)
    }

    private companion object {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val DEFAULT_WIDGET_STYLE = stringPreferencesKey("default_widget_style")
    }
}
