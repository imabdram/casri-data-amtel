package com.amtel.autorecharge.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "casri_data_amtel_settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val dataStore = context.dataStore

    object Keys {
        val MASTER_SWITCH = booleanPreferencesKey("cdar_master_switch")
        val AMTEL_PIN = stringPreferencesKey("cdar_amtel_pin")
        val AMTEL_SUBSCRIPTION_ID = intPreferencesKey("cdar_amtel_subscription_id")
        val PAYMENT_SMS_SUBSCRIPTION_ID = intPreferencesKey("cdar_payment_sms_subscription_id")
        val LATEST_EVC_BALANCE = doublePreferencesKey("cdar_latest_evc_balance")
        val USSD_DELAY_MS = intPreferencesKey("cdar_ussd_delay_ms")
        val EXTERNAL_REVIEW_WINDOW_MS = intPreferencesKey("cdar_external_review_window_ms")
        val SAHAL_SENDERS = stringPreferencesKey("cdar_sahal_senders")
        val MYCASH_SENDERS = stringPreferencesKey("cdar_mycash_senders")
        val AMTEL_CONFIRM_SENDERS = stringPreferencesKey("cdar_amtel_confirm_senders")
        val EVC_SENDERS = stringPreferencesKey("cdar_evc_senders")
        val THEME_MODE = stringPreferencesKey("cdar_theme_mode")
        val LAST_BACKUP_AT = longPreferencesKey("cdar_last_backup_at")
        val OVERLAY_ENABLED = booleanPreferencesKey("cdar_overlay_enabled")
    }

    val masterSwitch: Flow<Boolean> = dataStore.data
        .map { it[Keys.MASTER_SWITCH] ?: true }

    val amtelPin: Flow<String> = dataStore.data
        .map { it[Keys.AMTEL_PIN] ?: "" }

    val amtelSubscriptionId: Flow<Int> = dataStore.data
        .map { it[Keys.AMTEL_SUBSCRIPTION_ID] ?: -1 }

    val paymentSmsSubscriptionId: Flow<Int> = dataStore.data
        .map { it[Keys.PAYMENT_SMS_SUBSCRIPTION_ID] ?: PAYMENT_SMS_ANY_SIM }

    val latestEvcBalance: Flow<Double?> = dataStore.data
        .map { it[Keys.LATEST_EVC_BALANCE] }

    val ussdDelayMs: Flow<Int> = dataStore.data
        .map { it[Keys.USSD_DELAY_MS] ?: 6000 }

    val externalReviewWindowMs: Flow<Int> = dataStore.data
        .map { it[Keys.EXTERNAL_REVIEW_WINDOW_MS] ?: DEFAULT_EXTERNAL_REVIEW_WINDOW_MS }

    val sahalSenders: Flow<List<String>> = dataStore.data
        .map { parseSenderList(it[Keys.SAHAL_SENDERS], DEFAULT_SAHAL) }

    val mycashSenders: Flow<List<String>> = dataStore.data
        .map { parseSenderList(it[Keys.MYCASH_SENDERS], DEFAULT_MYCASH) }

    val amtelConfirmSenders: Flow<List<String>> = dataStore.data
        .map { parseSenderList(it[Keys.AMTEL_CONFIRM_SENDERS], DEFAULT_AMTEL_CONFIRM) }

    val evcSenders: Flow<List<String>> = dataStore.data
        .map { parseSenderList(it[Keys.EVC_SENDERS], DEFAULT_EVC) }

    val themeMode: Flow<ThemeMode> = dataStore.data
        .map { mode ->
            ThemeMode.entries.find { it.name == mode[Keys.THEME_MODE] } ?: ThemeMode.SYSTEM
        }

    val lastBackupAt: Flow<Long?> = dataStore.data
        .map { it[Keys.LAST_BACKUP_AT] }

    val overlayEnabled: Flow<Boolean> = dataStore.data
        .map { it[Keys.OVERLAY_ENABLED] ?: true }

    suspend fun setMasterSwitch(enabled: Boolean) {
        dataStore.edit { it[Keys.MASTER_SWITCH] = enabled }
    }

    suspend fun setAmtelPin(pin: String) {
        dataStore.edit { it[Keys.AMTEL_PIN] = pin }
    }

    suspend fun setAmtelSubscriptionId(id: Int) {
        dataStore.edit { it[Keys.AMTEL_SUBSCRIPTION_ID] = id }
    }

    suspend fun setPaymentSmsSubscriptionId(id: Int) {
        dataStore.edit { it[Keys.PAYMENT_SMS_SUBSCRIPTION_ID] = id }
    }

    suspend fun setLatestEvcBalance(balance: Double) {
        dataStore.edit { it[Keys.LATEST_EVC_BALANCE] = balance }
    }

    suspend fun setUssdDelayMs(delay: Int) {
        dataStore.edit { it[Keys.USSD_DELAY_MS] = delay }
    }

    suspend fun setExternalReviewWindowMs(windowMs: Int) {
        dataStore.edit { it[Keys.EXTERNAL_REVIEW_WINDOW_MS] = windowMs.coerceIn(MIN_EXTERNAL_REVIEW_WINDOW_MS, MAX_EXTERNAL_REVIEW_WINDOW_MS) }
    }

    suspend fun setSahalSenders(senders: List<String>) {
        dataStore.edit { it[Keys.SAHAL_SENDERS] = senders.joinToString(",") }
    }

    suspend fun setMycashSenders(senders: List<String>) {
        dataStore.edit { it[Keys.MYCASH_SENDERS] = senders.joinToString(",") }
    }

    suspend fun setAmtelConfirmSenders(senders: List<String>) {
        dataStore.edit { it[Keys.AMTEL_CONFIRM_SENDERS] = senders.joinToString(",") }
    }

    suspend fun setEvcSenders(senders: List<String>) {
        dataStore.edit { it[Keys.EVC_SENDERS] = senders.joinToString(",") }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLastBackupAt(time: Long) {
        dataStore.edit { it[Keys.LAST_BACKUP_AT] = time }
    }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
    }

    private fun parseSenderList(saved: String?, default: List<String>): List<String> {
        val value = saved?.takeIf { it.isNotBlank() }
        return value?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: default
    }

    enum class ThemeMode {
        LIGHT, DARK, SYSTEM
    }

    companion object {
        const val PAYMENT_SMS_NOT_ON_DEVICE = -1
        const val PAYMENT_SMS_ANY_SIM = -2
        const val DEFAULT_EXTERNAL_REVIEW_WINDOW_MS = 30 * 60 * 1000
        const val MIN_EXTERNAL_REVIEW_WINDOW_MS = 5 * 60 * 1000
        const val MAX_EXTERNAL_REVIEW_WINDOW_MS = 60 * 60 * 1000
        val DEFAULT_SAHAL = listOf("898")
        val DEFAULT_MYCASH = listOf("MYCASH")
        val DEFAULT_AMTEL_CONFIRM = listOf("913")
        val DEFAULT_EVC = listOf("192", "EVCPlus", "EVC PLUS")
    }
}
