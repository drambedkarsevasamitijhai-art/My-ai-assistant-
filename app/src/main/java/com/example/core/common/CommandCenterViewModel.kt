package com.example.core.common

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AiEngineService
import com.example.core.database.ActivityLogEntity
import com.example.core.database.AiInfinityDatabase
import com.example.core.database.AiInfinityRepository
import com.example.core.database.LocalModelEntity
import com.example.core.datastore.AiProviderType
import com.example.core.datastore.AppPreferences
import com.example.core.datastore.AppPreferencesManager
import com.example.core.design.AnimationIntensity
import com.example.core.design.AppThemeMode
import com.example.core.design.FontSizePreference
import com.example.core.security.KeystoreSecretManager
import com.example.core.storage.WorkspaceFileManager
import com.example.core.telemetry.DeviceTelemetry
import com.example.core.telemetry.DeviceTelemetryProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CommandCenterViewModel(application: Application) : AndroidViewModel(application) {

    val preferencesManager = AppPreferencesManager(application)
    val secretManager = KeystoreSecretManager(application)
    val telemetryProvider = DeviceTelemetryProvider(application)
    val workspaceFileManager = WorkspaceFileManager(application)
    val database = AiInfinityDatabase.getInstance(application)
    val repository = AiInfinityRepository(database)
    val aiEngine = AiEngineService(secretManager, telemetryProvider)

    val loadedPreferences: StateFlow<AppPreferences?> = preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val preferences: StateFlow<AppPreferences> = preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferences())

    private val _isSessionUnlocked = MutableStateFlow(false)
    val isSessionUnlocked: StateFlow<Boolean> = _isSessionUnlocked.asStateFlow()

    val recentActivity: StateFlow<List<ActivityLogEntity>> = repository.recentActivity
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localModels: StateFlow<List<LocalModelEntity>> = repository.localModels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _telemetry = MutableStateFlow(telemetryProvider.snapshot())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _currentAiTask = MutableStateFlow("Idle — Standby")
    val currentAiTask: StateFlow<String> = _currentAiTask.asStateFlow()

    private val _requestQueueCount = MutableStateFlow(0)
    val requestQueueCount: StateFlow<Int> = _requestQueueCount.asStateFlow()

    private val _totalRequestsThisSession = MutableStateFlow(0)
    val totalRequestsThisSession: StateFlow<Int> = _totalRequestsThisSession.asStateFlow()

    init {
        workspaceFileManager.ensureStarterProjectIfEmpty()
        viewModelScope.launch {
            localModels.collect { list ->
                if (list.isEmpty()) {
                    repository.seedInitialLocalModelsIfEmpty(list)
                }
            }
        }
    }

    fun unlockSession(methodLabel: String) {
        _isSessionUnlocked.value = true
        viewModelScope.launch {
            repository.logActivity(
                studio = "Biometric Gate",
                title = "Command Center Unlocked",
                detail = "Verified via $methodLabel",
                status = "Success"
            )
        }
    }

    fun lockSession() {
        _isSessionUnlocked.value = false
    }

    fun refreshTelemetry() {
        _telemetry.value = telemetryProvider.snapshot()
    }

    fun setTaskStatus(label: String, incrementQueue: Int = 0, incrementTotal: Boolean = false) {
        _currentAiTask.value = label
        _requestQueueCount.value = (_requestQueueCount.value + incrementQueue).coerceAtLeast(0)
        if (incrementTotal) {
            _totalRequestsThisSession.value += 1
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesManager.setThemeMode(mode) }
    }

    fun setAnimationIntensity(intensity: AnimationIntensity) {
        viewModelScope.launch { preferencesManager.setAnimationIntensity(intensity) }
    }

    fun setFontSize(size: FontSizePreference) {
        viewModelScope.launch { preferencesManager.setFontSize(size) }
    }

    fun setLanguage(language: String) {
        viewModelScope.launch { preferencesManager.setLanguage(language) }
    }

    fun setOnlineMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setOnlineMode(enabled)
            repository.logActivity(
                studio = "AI Core",
                title = if (enabled) "Switched to Online Mode" else "Switched to Offline Mode",
                detail = if (enabled) "Cloud providers enabled when network & consent active" else "Local-only deterministic engine active",
                status = if (enabled) "Success" else "Offline"
            )
        }
    }

    fun setProvider(provider: AiProviderType, modelId: String) {
        viewModelScope.launch {
            preferencesManager.setProvider(provider, modelId)
            repository.logActivity("AI Core", "Provider Updated", "${provider.displayName} • $modelId", "Saved")
        }
    }

    fun setCustomEndpoint(url: String) {
        viewModelScope.launch { preferencesManager.setCustomEndpoint(url) }
    }

    fun grantExternalAiConsent(granted: Boolean) {
        viewModelScope.launch {
            preferencesManager.setExternalAiConsent(granted)
            repository.logActivity(
                "Privacy Center",
                if (granted) "External AI Consent Granted" else "External AI Consent Revoked",
                "User-controlled external transmission policy updated",
                "Saved"
            )
        }
    }

    fun setShareContext(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setShareContext(enabled) }
    }

    fun setFaceLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setFaceLockEnabled(enabled)
            repository.logActivity(
                "Privacy Center",
                if (enabled) "Face Scan Lock Enabled" else "Face Scan Lock Disabled",
                "App launch biometric gate preference updated",
                "Saved"
            )
        }
    }

    fun setAutoTriggerFaceScan(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setAutoTriggerFaceScan(enabled) }
    }

    fun saveUserProfileAndOpen(name: String, mobile: String, dob: String) {
        _isSessionUnlocked.value = true
        viewModelScope.launch {
            preferencesManager.saveUserProfile(name, mobile, dob)
            repository.logActivity(
                studio = "Access Gate",
                title = "Profile Verified & Opened",
                detail = "Welcome ${name.trim()}",
                status = "Success"
            )
        }
    }

    fun updateUserName(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            preferencesManager.updateUserName(clean)
            repository.logActivity(
                studio = "Infinity Memory",
                title = "Remembered User Name",
                detail = "Saved name: $clean",
                status = "Success"
            )
        }
    }

    fun completeMediaAccessAndOpen(methodLabel: String = "Camera & Microphone Allowed") {
        _isSessionUnlocked.value = true
        viewModelScope.launch {
            preferencesManager.setAccessCompleted(true)
            repository.logActivity(
                studio = "Access Gate",
                title = "Command Center Opened",
                detail = methodLabel,
                status = "Success"
            )
        }
    }

    fun setWelcomeVoiceEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setWelcomeVoiceEnabled(enabled) }
    }

    fun setHeyInfinityHandsFreeEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setHeyInfinityHandsFreeEnabled(enabled) }
    }

    fun reopenAccessGate() {
        _isSessionUnlocked.value = false
        viewModelScope.launch { preferencesManager.setAccessCompleted(false) }
    }

    fun hasConfiguredCloudKey(): Boolean {
        return when (preferences.value.providerType) {
            AiProviderType.GEMINI_REST -> !secretManager.resolveGeminiApiKey().isNullOrBlank()
            AiProviderType.OPENAI_COMPATIBLE -> !secretManager.resolveOpenAiCompatibleKey().isNullOrBlank()
            AiProviderType.LOCAL_ENGINE -> true
        }
    }
}
