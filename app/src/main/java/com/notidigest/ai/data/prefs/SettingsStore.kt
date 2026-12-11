package com.notidigest.ai.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.notidigest.ai.data.ai.AiConfig
import com.notidigest.ai.data.ai.AiProviderType
import com.notidigest.ai.data.ai.AllAiProfiles
import com.notidigest.ai.worker.ScheduleConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "notidigest_settings")

class SettingsStore(private val context: Context) {

    val onboardingCompletedFlow: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_ONBOARDING_COMPLETED] ?: false
    }

    val excludedPackagesFlow: Flow<Set<String>> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_EXCLUDED_PACKAGES] ?: DEFAULT_EXCLUDED_PACKAGES
    }

    val maskOtpEnabledFlow: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_MASK_OTP] ?: true
    }

    val allAiProfilesFlow: Flow<AllAiProfiles> = context.settingsDataStore.data.map { prefs ->
        val activeProvider = AiProviderType.fromNameOrDefault(prefs[KEY_AI_PROVIDER])
        val legacyKeyEnc = prefs[KEY_AI_API_KEY_ENC_LEGACY].orEmpty()
        val legacyUrl = prefs[KEY_AI_BASE_URL_LEGACY].orEmpty()
        val legacyModel = prefs[KEY_AI_MODEL_LEGACY].orEmpty()

        val profilesMap = AiProviderType.entries.associateWith { type ->
            val perProviderKeyEnc = prefs[providerApiKeyPref(type)]
            val rawEncrypted = when {
                perProviderKeyEnc != null -> perProviderKeyEnc
                type == activeProvider && legacyKeyEnc.isNotBlank() -> legacyKeyEnc
                else -> ""
            }
            val decryptedKey = SecureKeyCipher.decrypt(rawEncrypted)

            val storedUrl = prefs[providerBaseUrlPref(type)]
                ?: if (type == activeProvider && legacyUrl.isNotBlank()) legacyUrl else null
            val storedModel = prefs[providerModelPref(type)]
                ?: if (type == activeProvider && legacyModel.isNotBlank()) legacyModel else null

            AiConfig(
                providerType = type,
                apiKey = decryptedKey,
                baseUrl = storedUrl?.takeIf { it.isNotBlank() } ?: type.defaultBaseUrl,
                model = AiProviderType.migrateDeprecatedModelIfNeeded(type, storedModel)
            )
        }

        AllAiProfiles(
            activeProvider = activeProvider,
            profiles = profilesMap
        )
    }

    val aiConfigFlow: Flow<AiConfig> = allAiProfilesFlow.map { it.activeConfig() }

    val scheduleConfigFlow: Flow<ScheduleConfig> = context.settingsDataStore.data.map { prefs ->
        ScheduleConfig(
            isEnabled = prefs[KEY_SCHEDULE_ENABLED] ?: false,
            slot1Enabled = prefs[KEY_SCHEDULE_SLOT1_ENABLED] ?: true,
            slot1Hour = prefs[KEY_SCHEDULE_SLOT1_HOUR] ?: 12,
            slot1Minute = prefs[KEY_SCHEDULE_SLOT1_MINUTE] ?: 0,
            slot2Enabled = prefs[KEY_SCHEDULE_SLOT2_ENABLED] ?: true,
            slot2Hour = prefs[KEY_SCHEDULE_SLOT2_HOUR] ?: 18,
            slot2Minute = prefs[KEY_SCHEDULE_SLOT2_MINUTE] ?: 30,
            onlyIfNewNotifications = prefs[KEY_SCHEDULE_ONLY_NEW] ?: true
        )
    }

    suspend fun getExcludedPackages(): Set<String> = excludedPackagesFlow.first()

    suspend fun getMaskOtpEnabled(): Boolean = maskOtpEnabledFlow.first()

    suspend fun getAiConfig(): AiConfig = aiConfigFlow.first()

    suspend fun getScheduleConfig(): ScheduleConfig = scheduleConfigFlow.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setMaskOtpEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_MASK_OTP] = enabled
        }
    }

    suspend fun setExcludedPackages(packages: Set<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_EXCLUDED_PACKAGES] = packages + REQUIRED_EXCLUDED_PACKAGES
        }
    }

    suspend fun saveAiConfig(config: AiConfig) {
        val type = config.providerType
        val encryptedKey = SecureKeyCipher.encrypt(config.apiKey.trim())
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_AI_PROVIDER] = type.name
            prefs[providerApiKeyPref(type)] = encryptedKey
            prefs[providerBaseUrlPref(type)] = config.effectiveBaseUrl()
            prefs[providerModelPref(type)] = config.effectiveModel()
        }
    }

    suspend fun saveScheduleConfig(config: ScheduleConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_SCHEDULE_ENABLED] = config.isEnabled
            prefs[KEY_SCHEDULE_SLOT1_ENABLED] = config.slot1Enabled
            prefs[KEY_SCHEDULE_SLOT1_HOUR] = config.slot1Hour.coerceIn(0, 23)
            prefs[KEY_SCHEDULE_SLOT1_MINUTE] = config.slot1Minute.coerceIn(0, 59)
            prefs[KEY_SCHEDULE_SLOT2_ENABLED] = config.slot2Enabled
            prefs[KEY_SCHEDULE_SLOT2_HOUR] = config.slot2Hour.coerceIn(0, 23)
            prefs[KEY_SCHEDULE_SLOT2_MINUTE] = config.slot2Minute.coerceIn(0, 59)
            prefs[KEY_SCHEDULE_ONLY_NEW] = config.onlyIfNewNotifications
        }
    }

    companion object {
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_EXCLUDED_PACKAGES = stringSetPreferencesKey("excluded_packages")
        private val KEY_MASK_OTP = booleanPreferencesKey("mask_otp_enabled")
        private val KEY_AI_PROVIDER = stringPreferencesKey("ai_provider")

        private val KEY_SCHEDULE_ENABLED = booleanPreferencesKey("schedule_enabled")
        private val KEY_SCHEDULE_SLOT1_ENABLED = booleanPreferencesKey("schedule_slot1_enabled")
        private val KEY_SCHEDULE_SLOT1_HOUR = intPreferencesKey("schedule_slot1_hour")
        private val KEY_SCHEDULE_SLOT1_MINUTE = intPreferencesKey("schedule_slot1_minute")
        private val KEY_SCHEDULE_SLOT2_ENABLED = booleanPreferencesKey("schedule_slot2_enabled")
        private val KEY_SCHEDULE_SLOT2_HOUR = intPreferencesKey("schedule_slot2_hour")
        private val KEY_SCHEDULE_SLOT2_MINUTE = intPreferencesKey("schedule_slot2_minute")
        private val KEY_SCHEDULE_ONLY_NEW = booleanPreferencesKey("schedule_only_new")

        // Fallback tương thích dữ liệu từ v1.2.0
        private val KEY_AI_API_KEY_ENC_LEGACY = stringPreferencesKey("ai_api_key_enc")
        private val KEY_AI_BASE_URL_LEGACY = stringPreferencesKey("ai_base_url")
        private val KEY_AI_MODEL_LEGACY = stringPreferencesKey("ai_model")

        private fun providerApiKeyPref(type: AiProviderType) =
            stringPreferencesKey("ai_key_${type.name}")

        private fun providerBaseUrlPref(type: AiProviderType) =
            stringPreferencesKey("ai_url_${type.name}")

        private fun providerModelPref(type: AiProviderType) =
            stringPreferencesKey("ai_model_${type.name}")

        val REQUIRED_EXCLUDED_PACKAGES = setOf(
            "com.notidigest.ai"
        )

        val DEFAULT_EXCLUDED_PACKAGES = setOf(
            "com.notidigest.ai",
            "com.android.systemui",
            "android",
            "com.android.providers.downloads"
        )
    }
}
