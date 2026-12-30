package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ChatMessageAnimationStyle
import com.example.ui.theme.ChatThemeConfig
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.io.IOException

private val Context.satThemePreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sat_theme_preferences"
)

data class SupportedLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String
)

val SUPPORTED_LANGUAGES: List<SupportedLanguage> = listOf(
    SupportedLanguage("en", "English", "English"),
    SupportedLanguage("es", "Spanish", "Español"),
    SupportedLanguage("fr", "French", "Français"),
    SupportedLanguage("pt", "Portuguese", "Português"),
    SupportedLanguage("de", "German", "Deutsch"),
    SupportedLanguage("zh", "Chinese", "中文"),
    SupportedLanguage("ar", "Arabic", "العربية"),
    SupportedLanguage("hi", "Hindi", "हिन्दी"),
    SupportedLanguage("ja", "Japanese", "日本語"),
    SupportedLanguage("ko", "Korean", "한국어"),
    SupportedLanguage("sn", "Shona", "chiShona"),
    SupportedLanguage("nd", "Ndebele", "isiNdebele"),
    SupportedLanguage("sw", "Swahili", "Kiswahili"),
    SupportedLanguage("it", "Italian", "Italiano"),
    SupportedLanguage("ru", "Russian", "Русский")
)

fun findSupportedLanguageByCode(code: String?): SupportedLanguage {
    return SUPPORTED_LANGUAGES.firstOrNull { it.code.equals(code, ignoreCase = true) }
        ?: SUPPORTED_LANGUAGES.first()
}

class ThemePreferencesRepository(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.applicationContext.satThemePreferencesDataStore)

    val themeModeFlow: Flow<ThemeMode> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            ThemeMode.fromStorageKey(preferences[KEY_THEME_MODE])
        }

    val defaultChatThemeFlow: Flow<ChatThemeConfig> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            ChatThemeConfig.fromJsonString(preferences[KEY_DEFAULT_CHAT_THEME]) ?: ChatThemeConfig()
        }

    val perChatThemesFlow: Flow<Map<String, ChatThemeConfig>> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            parsePerChatMap(preferences[KEY_PER_CHAT_THEMES])
        }

    val chatMessageAnimationStyleFlow: Flow<ChatMessageAnimationStyle> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            ChatMessageAnimationStyle.fromStorageKey(preferences[KEY_CHAT_MESSAGE_ANIMATION])
        }

    val preferredLanguageCodeFlow: Flow<String> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            findSupportedLanguageByCode(preferences[KEY_PREFERRED_LANGUAGE_CODE]).code
        }

    val autoTranslateMessagesFlow: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_AUTO_TRANSLATE_MESSAGES] ?: false
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[KEY_THEME_MODE] = mode.storageKey
        }
    }

    suspend fun setDefaultChatTheme(config: ChatThemeConfig) {
        dataStore.edit { preferences ->
            preferences[KEY_DEFAULT_CHAT_THEME] = config.toJsonString()
        }
    }

    suspend fun setChatThemeForChat(chatId: String, config: ChatThemeConfig) {
        dataStore.edit { preferences ->
            val currentMap = parsePerChatMap(preferences[KEY_PER_CHAT_THEMES]).toMutableMap()
            currentMap[chatId] = config
            preferences[KEY_PER_CHAT_THEMES] = serializePerChatMap(currentMap)
        }
    }

    suspend fun clearChatThemeForChat(chatId: String) {
        dataStore.edit { preferences ->
            val currentMap = parsePerChatMap(preferences[KEY_PER_CHAT_THEMES]).toMutableMap()
            currentMap.remove(chatId)
            preferences[KEY_PER_CHAT_THEMES] = serializePerChatMap(currentMap)
        }
    }

    suspend fun applyChatThemeToAllChats(config: ChatThemeConfig) {
        dataStore.edit { preferences ->
            preferences[KEY_DEFAULT_CHAT_THEME] = config.toJsonString()
            preferences.remove(KEY_PER_CHAT_THEMES)
        }
    }

    suspend fun setChatMessageAnimationStyle(style: ChatMessageAnimationStyle) {
        dataStore.edit { preferences ->
            preferences[KEY_CHAT_MESSAGE_ANIMATION] = style.storageKey
        }
    }

    suspend fun setPreferredLanguageCode(code: String) {
        val safeCode = findSupportedLanguageByCode(code).code
        dataStore.edit { preferences ->
            preferences[KEY_PREFERRED_LANGUAGE_CODE] = safeCode
        }
    }

    suspend fun setAutoTranslateMessages(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_AUTO_TRANSLATE_MESSAGES] = enabled
        }
    }

    private fun parsePerChatMap(raw: String?): Map<String, ChatThemeConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = linkedMapOf<String, ChatThemeConfig>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val chatId = keys.next()
                val cfg = ChatThemeConfig.fromJsonString(root.optString(chatId))
                if (cfg != null) {
                    result[chatId] = cfg
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun serializePerChatMap(map: Map<String, ChatThemeConfig>): String {
        val root = JSONObject()
        map.forEach { (chatId, cfg) ->
            root.put(chatId, cfg.toJsonString())
        }
        return root.toString()
    }

    private companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_DEFAULT_CHAT_THEME = stringPreferencesKey("default_chat_theme")
        val KEY_PER_CHAT_THEMES = stringPreferencesKey("per_chat_themes")
        val KEY_CHAT_MESSAGE_ANIMATION = stringPreferencesKey("chat_message_animation")
        val KEY_PREFERRED_LANGUAGE_CODE = stringPreferencesKey("preferred_language_code")
        val KEY_AUTO_TRANSLATE_MESSAGES = booleanPreferencesKey("auto_translate_messages")
    }
}
