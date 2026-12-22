package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.localization.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "ks_track_prefs")

data class UserPrefs(
    val language: AppLanguage = AppLanguage.EN,
    val retentionHours: Int = 5,
    val trackingEnabled: Boolean = false,
    val intervalSeconds: Int = 60,
    val highAccuracyGps: Boolean = true,
    val autoSyncEnabled: Boolean = true,
    val appLockEnabled: Boolean = false,
    val pinHash: String = "",
    val emergencyName: String = "",
    val emergencyPhone: String = "",
    val hotspotRefName: String = "KS-Phon Track",
    val defaultRecoveryMessage: String = "This phone belongs to the account owner. Please call the emergency contact to return it.",
    val baselineSimCount: Int = -1,
    val baselineSimSummary: String = ""
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val RETENTION_HOURS = intPreferencesKey("retention_hours")
        val TRACKING_ENABLED = booleanPreferencesKey("tracking_enabled")
        val INTERVAL_SECONDS = intPreferencesKey("interval_seconds")
        val HIGH_ACCURACY = booleanPreferencesKey("high_accuracy_gps")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync_enabled")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val EMERGENCY_NAME = stringPreferencesKey("emergency_name")
        val EMERGENCY_PHONE = stringPreferencesKey("emergency_phone")
        val HOTSPOT_REF = stringPreferencesKey("hotspot_ref_name")
        val RECOVERY_MSG = stringPreferencesKey("default_recovery_message")
        val BASELINE_SIM_COUNT = intPreferencesKey("baseline_sim_count")
        val BASELINE_SIM_SUMMARY = stringPreferencesKey("baseline_sim_summary")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { p ->
        val langRaw = p[Keys.LANGUAGE] ?: AppLanguage.EN.name
        val lang = enumValues<AppLanguage>().firstOrNull { it.name == langRaw } ?: AppLanguage.EN
        UserPrefs(
            language = lang,
            retentionHours = p[Keys.RETENTION_HOURS] ?: 5,
            trackingEnabled = p[Keys.TRACKING_ENABLED] ?: false,
            intervalSeconds = p[Keys.INTERVAL_SECONDS] ?: 60,
            highAccuracyGps = p[Keys.HIGH_ACCURACY] ?: true,
            autoSyncEnabled = p[Keys.AUTO_SYNC] ?: true,
            appLockEnabled = p[Keys.APP_LOCK] ?: false,
            pinHash = p[Keys.PIN_HASH] ?: "",
            emergencyName = p[Keys.EMERGENCY_NAME] ?: "",
            emergencyPhone = p[Keys.EMERGENCY_PHONE] ?: "",
            hotspotRefName = p[Keys.HOTSPOT_REF] ?: "KS-Phon Track",
            defaultRecoveryMessage = p[Keys.RECOVERY_MSG]
                ?: "This phone belongs to the account owner. Please call the emergency contact to return it.",
            baselineSimCount = p[Keys.BASELINE_SIM_COUNT] ?: -1,
            baselineSimSummary = p[Keys.BASELINE_SIM_SUMMARY] ?: ""
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setRetentionHours(hours: Int) {
        context.dataStore.edit { it[Keys.RETENTION_HOURS] = hours }
    }

    suspend fun setTrackingEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TRACKING_ENABLED] = enabled }
    }

    suspend fun setIntervalSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.INTERVAL_SECONDS] = seconds }
    }

    suspend fun setHighAccuracy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIGH_ACCURACY] = enabled }
    }

    suspend fun setAutoSync(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SYNC] = enabled }
    }

    suspend fun setAppLock(enabled: Boolean, pinHash: String? = null) {
        context.dataStore.edit {
            it[Keys.APP_LOCK] = enabled
            if (pinHash != null) it[Keys.PIN_HASH] = pinHash
        }
    }

    suspend fun saveEmergencyContact(name: String, phone: String) {
        context.dataStore.edit {
            it[Keys.EMERGENCY_NAME] = name.trim()
            it[Keys.EMERGENCY_PHONE] = phone.trim()
        }
    }

    suspend fun saveRecoveryMessage(message: String) {
        context.dataStore.edit { it[Keys.RECOVERY_MSG] = message.trim().take(280) }
    }

    suspend fun saveSimBaseline(count: Int, summary: String) {
        context.dataStore.edit {
            it[Keys.BASELINE_SIM_COUNT] = count
            it[Keys.BASELINE_SIM_SUMMARY] = summary
        }
    }
}
