package com.espressoprofessor.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.espressoprofessor.app.data.local.entity.ThemeMode
import com.espressoprofessor.app.domain.engine.DialInRuleEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.espressoDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "espresso_settings"
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val geminiApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val defaultInnerBurr: Int = DEFAULT_INNER_BURR,
    val reactivatedBeanIds: Set<Long> = emptySet(),
    val autoUpdateCheckEnabled: Boolean = true,
    val dismissedUpdateTag: String = ""
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-4-hydrogen"
        const val DEFAULT_INNER_BURR = 6
    }
}

class SettingsDataStore(context: Context) {

    private val dataStore = context.applicationContext.espressoDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val DEFAULT_INNER_BURR = intPreferencesKey("default_inner_burr")
        val REACTIVATED_BEAN_IDS = stringSetPreferencesKey("reactivated_bean_ids")
        val AUTO_UPDATE_CHECK = booleanPreferencesKey("auto_update_check")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
    }

    val settings: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK
            val apiKey = prefs[Keys.GEMINI_API_KEY].orEmpty()
            val model = prefs[Keys.GEMINI_MODEL]
                ?.takeIf { it.isNotBlank() }
                ?: AppSettings.DEFAULT_GEMINI_MODEL
            val innerBurr = (prefs[Keys.DEFAULT_INNER_BURR] ?: AppSettings.DEFAULT_INNER_BURR)
                .coerceIn(DialInRuleEngine.MIN_INNER_BURR, DialInRuleEngine.MAX_INNER_BURR)
            val reactivatedIds = prefs[Keys.REACTIVATED_BEAN_IDS]
                .orEmpty()
                .mapNotNull { it.toLongOrNull() }
                .toSet()
            val autoUpdateCheckEnabled = prefs[Keys.AUTO_UPDATE_CHECK] ?: true
            val dismissedUpdateTag = prefs[Keys.DISMISSED_UPDATE_TAG].orEmpty()

            AppSettings(
                themeMode = themeMode,
                geminiApiKey = apiKey,
                geminiModel = model,
                defaultInnerBurr = innerBurr,
                reactivatedBeanIds = reactivatedIds,
                autoUpdateCheckEnabled = autoUpdateCheckEnabled,
                dismissedUpdateTag = dismissedUpdateTag
            )
        }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        dataStore.edit { prefs ->
            prefs[Keys.GEMINI_API_KEY] = apiKey.trim()
        }
    }

    suspend fun setGeminiModel(model: String) {
        dataStore.edit { prefs ->
            prefs[Keys.GEMINI_MODEL] = model.trim().ifBlank { AppSettings.DEFAULT_GEMINI_MODEL }
        }
    }

    suspend fun setDefaultInnerBurr(innerBurr: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_INNER_BURR] = innerBurr.coerceIn(
                DialInRuleEngine.MIN_INNER_BURR,
                DialInRuleEngine.MAX_INNER_BURR
            )
        }
    }

    suspend fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_UPDATE_CHECK] = enabled
        }
    }

    suspend fun setDismissedUpdateTag(tag: String) {
        dataStore.edit { prefs ->
            prefs[Keys.DISMISSED_UPDATE_TAG] = tag.trim()
        }
    }

    suspend fun markBeanReactivated(beanId: Long) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.REACTIVATED_BEAN_IDS].orEmpty().toMutableSet()
            current.add(beanId.toString())
            prefs[Keys.REACTIVATED_BEAN_IDS] = current
        }
    }

    suspend fun clearBeanReactivated(beanId: Long) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.REACTIVATED_BEAN_IDS].orEmpty().toMutableSet()
            if (current.remove(beanId.toString())) {
                prefs[Keys.REACTIVATED_BEAN_IDS] = current
            }
        }
    }

    suspend fun applyRestoredSettings(
        themeMode: ThemeMode,
        geminiModel: String,
        defaultInnerBurr: Int,
        reactivatedBeanIds: Set<Long>
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
            prefs[Keys.GEMINI_MODEL] = geminiModel.trim().ifBlank { AppSettings.DEFAULT_GEMINI_MODEL }
            prefs[Keys.DEFAULT_INNER_BURR] = defaultInnerBurr.coerceIn(
                DialInRuleEngine.MIN_INNER_BURR,
                DialInRuleEngine.MAX_INNER_BURR
            )
            prefs[Keys.REACTIVATED_BEAN_IDS] = reactivatedBeanIds.map { it.toString() }.toSet()
        }
    }
}
