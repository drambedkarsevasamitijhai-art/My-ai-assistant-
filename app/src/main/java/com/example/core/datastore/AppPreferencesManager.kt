package com.example.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.design.AnimationIntensity
import com.example.core.design.AppThemeMode
import com.example.core.design.FontSizePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "ai_infinity_settings")

enum class AiProviderType(val displayName: String, val isCloud: Boolean) {
    LOCAL_ENGINE("On-Device Local Engine", false),
    GEMINI_REST("Google Gemini REST API", true),
    OPENAI_COMPATIBLE("OpenAI-Compatible Endpoint", true)
}

data class AppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.AI_BRAIN,
    val animationIntensity: AnimationIntensity = AnimationIntensity.FULL,
    val fontSize: FontSizePreference = FontSizePreference.STANDARD,
    val language: String = "English",
    val isOnlineModeEnabled: Boolean = true,
    val providerType: AiProviderType = AiProviderType.GEMINI_REST,
    val activeModelId: String = "gemini-2.5-flash",
    val customEndpointUrl: String = "https://api.openai.com/v1/chat/completions",
    val hasExternalAiConsent: Boolean = false,
    val shareContextWithAi: Boolean = true,
    val editorFontSizeSp: Int = 13,
    val editorWordWrap: Boolean = false,
    val editorAutoSave: Boolean = true,
    val editorDarkTheme: Boolean = true,
    val faceLockEnabled: Boolean = false,
    val autoTriggerFaceScan: Boolean = false,
    val isAccessCompleted: Boolean = false,
    val userName: String = "",
    val userMobileNumber: String = "",
    val userDateOfBirth: String = "",
    val welcomeVoiceEnabled: Boolean = true,
    val heyInfinityHandsFreeEnabled: Boolean = true
)

class AppPreferencesManager(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ANIMATION_INTENSITY = stringPreferencesKey("animation_intensity")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val LANGUAGE = stringPreferencesKey("language")
        val ONLINE_MODE = booleanPreferencesKey("online_mode")
        val PROVIDER_TYPE = stringPreferencesKey("provider_type")
        val ACTIVE_MODEL_ID = stringPreferencesKey("active_model_id")
        val CUSTOM_ENDPOINT_URL = stringPreferencesKey("custom_endpoint_url")
        val EXTERNAL_AI_CONSENT = booleanPreferencesKey("external_ai_consent")
        val SHARE_CONTEXT = booleanPreferencesKey("share_context")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size")
        val EDITOR_WORD_WRAP = booleanPreferencesKey("editor_word_wrap")
        val EDITOR_AUTO_SAVE = booleanPreferencesKey("editor_auto_save")
        val EDITOR_DARK_THEME = booleanPreferencesKey("editor_dark_theme")
        val FACE_LOCK_ENABLED = booleanPreferencesKey("face_lock_enabled")
        val AUTO_TRIGGER_FACE_SCAN = booleanPreferencesKey("auto_trigger_face_scan")
        val ACCESS_COMPLETED = booleanPreferencesKey("access_completed")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_MOBILE = stringPreferencesKey("user_mobile")
        val USER_DOB = stringPreferencesKey("user_dob")
        val WELCOME_VOICE_ENABLED = booleanPreferencesKey("welcome_voice_enabled")
        val HEY_INFINITY_HANDS_FREE = booleanPreferencesKey("hey_infinity_hands_free")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.AI_BRAIN,
            animationIntensity = prefs[Keys.ANIMATION_INTENSITY]?.let { runCatching { AnimationIntensity.valueOf(it) }.getOrNull() }
                ?: AnimationIntensity.FULL,
            fontSize = prefs[Keys.FONT_SIZE]?.let { runCatching { FontSizePreference.valueOf(it) }.getOrNull() }
                ?: FontSizePreference.STANDARD,
            language = prefs[Keys.LANGUAGE] ?: "English",
            isOnlineModeEnabled = prefs[Keys.ONLINE_MODE] ?: true,
            providerType = prefs[Keys.PROVIDER_TYPE]?.let { runCatching { AiProviderType.valueOf(it) }.getOrNull() }
                ?: AiProviderType.GEMINI_REST,
            activeModelId = prefs[Keys.ACTIVE_MODEL_ID] ?: "gemini-2.5-flash",
            customEndpointUrl = prefs[Keys.CUSTOM_ENDPOINT_URL] ?: "https://api.openai.com/v1/chat/completions",
            hasExternalAiConsent = prefs[Keys.EXTERNAL_AI_CONSENT] ?: false,
            shareContextWithAi = prefs[Keys.SHARE_CONTEXT] ?: true,
            editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 13,
            editorWordWrap = prefs[Keys.EDITOR_WORD_WRAP] ?: false,
            editorAutoSave = prefs[Keys.EDITOR_AUTO_SAVE] ?: true,
            editorDarkTheme = prefs[Keys.EDITOR_DARK_THEME] ?: true,
            faceLockEnabled = prefs[Keys.FACE_LOCK_ENABLED] ?: false,
            autoTriggerFaceScan = prefs[Keys.AUTO_TRIGGER_FACE_SCAN] ?: false,
            isAccessCompleted = prefs[Keys.ACCESS_COMPLETED] ?: false,
            userName = prefs[Keys.USER_NAME] ?: "",
            userMobileNumber = prefs[Keys.USER_MOBILE] ?: "",
            userDateOfBirth = prefs[Keys.USER_DOB] ?: "",
            welcomeVoiceEnabled = prefs[Keys.WELCOME_VOICE_ENABLED] ?: true,
            heyInfinityHandsFreeEnabled = prefs[Keys.HEY_INFINITY_HANDS_FREE] ?: true
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAnimationIntensity(intensity: AnimationIntensity) {
        context.dataStore.edit { it[Keys.ANIMATION_INTENSITY] = intensity.name }
    }

    suspend fun setFontSize(size: FontSizePreference) {
        context.dataStore.edit { it[Keys.FONT_SIZE] = size.name }
    }

    suspend fun setLanguage(language: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setOnlineMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ONLINE_MODE] = enabled }
    }

    suspend fun setProvider(provider: AiProviderType, modelId: String) {
        context.dataStore.edit {
            it[Keys.PROVIDER_TYPE] = provider.name
            it[Keys.ACTIVE_MODEL_ID] = modelId
        }
    }

    suspend fun setCustomEndpoint(url: String) {
        context.dataStore.edit { it[Keys.CUSTOM_ENDPOINT_URL] = url }
    }

    suspend fun setExternalAiConsent(granted: Boolean) {
        context.dataStore.edit { it[Keys.EXTERNAL_AI_CONSENT] = granted }
    }

    suspend fun setShareContext(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHARE_CONTEXT] = enabled }
    }

    suspend fun setFaceLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FACE_LOCK_ENABLED] = enabled }
    }

    suspend fun setAutoTriggerFaceScan(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_TRIGGER_FACE_SCAN] = enabled }
    }

    suspend fun setAccessCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ACCESS_COMPLETED] = completed }
    }

    suspend fun saveUserProfile(name: String, mobile: String, dob: String) {
        context.dataStore.edit {
            it[Keys.USER_NAME] = name.trim()
            it[Keys.USER_MOBILE] = mobile.trim()
            it[Keys.USER_DOB] = dob.trim()
            it[Keys.ACCESS_COMPLETED] = true
        }
    }

    suspend fun updateUserName(name: String) {
        val clean = name.trim()
        if (clean.isNotBlank()) {
            context.dataStore.edit {
                it[Keys.USER_NAME] = clean
            }
        }
    }

    suspend fun setWelcomeVoiceEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WELCOME_VOICE_ENABLED] = enabled }
    }

    suspend fun setHeyInfinityHandsFreeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HEY_INFINITY_HANDS_FREE] = enabled }
    }

    suspend fun updateEditorPrefs(fontSize: Int, wordWrap: Boolean, autoSave: Boolean, darkTheme: Boolean) {
        context.dataStore.edit {
            it[Keys.EDITOR_FONT_SIZE] = fontSize
            it[Keys.EDITOR_WORD_WRAP] = wordWrap
            it[Keys.EDITOR_AUTO_SAVE] = autoSave
            it[Keys.EDITOR_DARK_THEME] = darkTheme
        }
    }
}
