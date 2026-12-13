package com.notidigest.ai.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.notidigest.ai.data.ai.AiConfig
import com.notidigest.ai.data.ai.AiProviderType
import com.notidigest.ai.data.ai.AllAiProfiles
import com.notidigest.ai.ui.theme.UiThemeConfig
import com.notidigest.ai.worker.ScheduleConfig
import com.notidigest.ai.worker.ScheduleSlot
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
                baseUrl = AiProviderType.normalizeBaseUrl(type, storedUrl),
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
        val decodedSlots = ScheduleConfig.decodeSlots(prefs[KEY_SCHEDULE_SLOTS_JSON])
        val slots = decodedSlots ?: listOf(
            ScheduleSlot(
                id = "slot_1",
                hour = prefs[KEY_SCHEDULE_SLOT1_HOUR] ?: 12,
                minute = prefs[KEY_SCHEDULE_SLOT1_MINUTE] ?: 0,
                enabled = prefs[KEY_SCHEDULE_SLOT1_ENABLED] ?: true
            ),
            ScheduleSlot(
                id = "slot_2",
                hour = prefs[KEY_SCHEDULE_SLOT2_HOUR] ?: 18,
                minute = prefs[KEY_SCHEDULE_SLOT2_MINUTE] ?: 30,
                enabled = prefs[KEY_SCHEDULE_SLOT2_ENABLED] ?: true
            )
        )
        ScheduleConfig(
            isEnabled = prefs[KEY_SCHEDULE_ENABLED] ?: false,
            slots = slots,
            onlyIfNewNotifications = prefs[KEY_SCHEDULE_ONLY_NEW] ?: true
        )
    }

    val uiThemeConfigFlow: Flow<UiThemeConfig> = context.settingsDataStore.data.map { prefs ->
        UiThemeConfig.fromStored(
            presetName = prefs[KEY_UI_THEME_PRESET],
            modeName = prefs[KEY_UI_THEME_MODE],
            cardStyleName = prefs[KEY_UI_CARD_STYLE],
            contrastName = prefs[KEY_UI_CONTRAST_LEVEL],
            densityName = prefs[KEY_UI_LAYOUT_DENSITY]
        )
    }

    val autoCheckUpdateEnabledFlow: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_AUTO_CHECK_UPDATE] ?: true
    }

    suspend fun getAutoCheckUpdateEnabled(): Boolean = autoCheckUpdateEnabledFlow.first()

    suspend fun setAutoCheckUpdateEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_AUTO_CHECK_UPDATE] = enabled
        }
    }

    suspend fun getLastUpdateCheckMs(): Long = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_LAST_UPDATE_CHECK_MS] ?: 0L
    }.first()

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_LAST_UPDATE_CHECK_MS] = timestampMs
        }
    }

    suspend fun getLastNotifiedUpdateTag(): String = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_LAST_NOTIFIED_UPDATE_TAG].orEmpty()
    }.first()

    suspend fun setLastNotifiedUpdateTag(tag: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_LAST_NOTIFIED_UPDATE_TAG] = tag
        }
    }

    suspend fun getDismissedUpdateTag(): String = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_DISMISSED_UPDATE_TAG].orEmpty()
    }.first()

    suspend fun setDismissedUpdateTag(tag: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_DISMISSED_UPDATE_TAG] = tag
        }
    }

    suspend fun getPriorityScaleV2Migrated(): Boolean = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_PRIORITY_SCALE_V2_MIGRATED] ?: false
    }.first()

    suspend fun setPriorityScaleV2Migrated(migrated: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_PRIORITY_SCALE_V2_MIGRATED] = migrated
        }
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
        val cleanKey = config.apiKey.trim()
        val encryptedKey = if (cleanKey.isEmpty()) "" else SecureKeyCipher.encrypt(cleanKey)
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_AI_PROVIDER] = type.name
            prefs[providerApiKeyPref(type)] = encryptedKey
            prefs[providerBaseUrlPref(type)] = config.effectiveBaseUrl()
            prefs[providerModelPref(type)] = config.effectiveModel()
        }
    }

    suspend fun saveScheduleConfig(config: ScheduleConfig) {
        val safeSlots = config.slots.ifEmpty { ScheduleConfig.DEFAULT_SLOTS }
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_SCHEDULE_ENABLED] = config.isEnabled
            prefs[KEY_SCHEDULE_SLOTS_JSON] = ScheduleConfig.encodeSlots(safeSlots)
            prefs[KEY_SCHEDULE_ONLY_NEW] = config.onlyIfNewNotifications
        }
    }

    suspend fun saveUiThemeConfig(config: UiThemeConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_UI_THEME_PRESET] = config.preset.name
            prefs[KEY_UI_THEME_MODE] = config.themeMode.name
            prefs[KEY_UI_CARD_STYLE] = config.cardStyle.name
            prefs[KEY_UI_CONTRAST_LEVEL] = config.contrastLevel.name
            prefs[KEY_UI_LAYOUT_DENSITY] = config.layoutDensity.name
        }
    }

    companion object {
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_EXCLUDED_PACKAGES = stringSetPreferencesKey("excluded_packages")
        private val KEY_MASK_OTP = booleanPreferencesKey("mask_otp_enabled")
        private val KEY_AI_PROVIDER = stringPreferencesKey("ai_provider")

        private val KEY_SCHEDULE_ENABLED = booleanPreferencesKey("schedule_enabled")
        private val KEY_SCHEDULE_SLOTS_JSON = stringPreferencesKey("schedule_slots_json")
        private val KEY_SCHEDULE_SLOT1_ENABLED = booleanPreferencesKey("schedule_slot1_enabled")
        private val KEY_SCHEDULE_SLOT1_HOUR = intPreferencesKey("schedule_slot1_hour")
        private val KEY_SCHEDULE_SLOT1_MINUTE = intPreferencesKey("schedule_slot1_minute")
        private val KEY_SCHEDULE_SLOT2_ENABLED = booleanPreferencesKey("schedule_slot2_enabled")
        private val KEY_SCHEDULE_SLOT2_HOUR = intPreferencesKey("schedule_slot2_hour")
        private val KEY_SCHEDULE_SLOT2_MINUTE = intPreferencesKey("schedule_slot2_minute")
        private val KEY_SCHEDULE_ONLY_NEW = booleanPreferencesKey("schedule_only_new")

        private val KEY_UI_THEME_PRESET = stringPreferencesKey("ui_theme_preset")
        private val KEY_UI_THEME_MODE = stringPreferencesKey("ui_theme_mode")
        private val KEY_UI_CARD_STYLE = stringPreferencesKey("ui_card_style")
        private val KEY_UI_CONTRAST_LEVEL = stringPreferencesKey("ui_contrast_level")
        private val KEY_UI_LAYOUT_DENSITY = stringPreferencesKey("ui_layout_density")

        private val KEY_AUTO_CHECK_UPDATE = booleanPreferencesKey("auto_check_update_enabled")
        private val KEY_LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        private val KEY_LAST_NOTIFIED_UPDATE_TAG = stringPreferencesKey("last_notified_update_tag")
        private val KEY_DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
        private val KEY_PRIORITY_SCALE_V2_MIGRATED = booleanPreferencesKey("priority_scale_v2_migrated")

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
