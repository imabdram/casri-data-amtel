package com.amtel.autorecharge.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.amtel.autorecharge.domain.automation.AutomaticRechargeSwitch
import com.amtel.autorecharge.domain.usecase.RechargeSettings
import com.amtel.autorecharge.domain.ussd.PaymentSmsSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "casri_data_amtel_settings")

@Singleton
class SettingsDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) : RechargeSettings, AutomaticRechargeSwitch {

    private val dataStore = context.dataStore

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            dataStore.edit { preferences ->
                val storedPin = preferences[Keys.AMTEL_PIN].orEmpty()
                if (storedPin.isNotEmpty() && !storedPin.startsWith(ENCRYPTED_PIN_PREFIX)) {
                    preferences[Keys.AMTEL_PIN] = encryptPin(storedPin)
                }
            }
        }
    }

    object Keys {
        val MASTER_SWITCH = booleanPreferencesKey("cdar_master_switch")
        val AMTEL_PIN = stringPreferencesKey("cdar_amtel_pin")
        val APP_LOCK_PIN = stringPreferencesKey("cdar_app_lock_pin")
        val APP_LOCK_ENABLED = booleanPreferencesKey("cdar_app_lock_enabled")
        val APP_LOCK_BIOMETRICS = booleanPreferencesKey("cdar_app_lock_biometrics")
        val APP_LOCK_TIMEOUT_MS = longPreferencesKey("cdar_app_lock_timeout_ms")
        val AMTEL_SUBSCRIPTION_ID = intPreferencesKey("cdar_amtel_subscription_id")
        val AMTEL_SIM_NOT_ON_DEVICE = booleanPreferencesKey("cdar_amtel_sim_not_on_device")
        val PAYMENT_SMS_SUBSCRIPTION_ID = intPreferencesKey("cdar_payment_sms_subscription_id")
        val PAYMENT_SMS_SOURCE_CONFIGURED = booleanPreferencesKey("cdar_payment_sms_source_configured")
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
        val OVERLAY_COUNTDOWN_SECONDS = intPreferencesKey("cdar_overlay_countdown_seconds")
        val AUTO_RETRY_AFTER_CALL_INTERRUPT = booleanPreferencesKey("cdar_auto_retry_after_call_interrupt")

        val PENDING_WIPE = booleanPreferencesKey("cdar_pending_wipe")
        val WIPE_REASON = stringPreferencesKey("cdar_wipe_reason")
    }

    override val masterSwitch: Flow<Boolean> = dataStore.data
        .map { it[Keys.MASTER_SWITCH] ?: true }

    override val amtelPin: Flow<String> = dataStore.data
        .map { decryptPin(it[Keys.AMTEL_PIN].orEmpty()).orEmpty() }

    val appLockPin: Flow<String> = dataStore.data
        .map { decryptPin(it[Keys.APP_LOCK_PIN].orEmpty()) ?: APP_LOCK_PIN_UNREADABLE }

    val appLockEnabled: Flow<Boolean> = dataStore.data
        .map { it[Keys.APP_LOCK_ENABLED] ?: true }

    val appLockBiometrics: Flow<Boolean> = dataStore.data
        .map { it[Keys.APP_LOCK_BIOMETRICS] ?: false }

    val appLockTimeoutMs: Flow<Long> = dataStore.data
        .map { it[Keys.APP_LOCK_TIMEOUT_MS] ?: DEFAULT_APP_LOCK_TIMEOUT_MS }

    override val amtelSubscriptionId: Flow<Int> = dataStore.data
        .map { it[Keys.AMTEL_SUBSCRIPTION_ID] ?: -1 }

    override val amtelSimNotOnDevice: Flow<Boolean> = dataStore.data
        .map { it[Keys.AMTEL_SIM_NOT_ON_DEVICE] ?: false }

    val paymentSmsSubscriptionId: Flow<Int> = dataStore.data
        .map { it[Keys.PAYMENT_SMS_SUBSCRIPTION_ID] ?: PaymentSmsSource.BOTH_SIMS }

    /**
     * False until the operator (or the first-run default rule) chooses a payment SMS source.
     * Existing installs that already saved a source are treated as configured.
     */
    val paymentSmsSourceConfigured: Flow<Boolean> = dataStore.data
        .map {
            it[Keys.PAYMENT_SMS_SOURCE_CONFIGURED]
                ?: (it[Keys.PAYMENT_SMS_SUBSCRIPTION_ID] != null)
        }

    val latestEvcBalance: Flow<Double?> = dataStore.data
        .map { it[Keys.LATEST_EVC_BALANCE] }

    override val ussdDelayMs: Flow<Int> = dataStore.data
        .map { it[Keys.USSD_DELAY_MS] ?: 6000 }

    override val externalReviewWindowMs: Flow<Int> = dataStore.data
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

    /** True while a device-removal wipe is waiting for in-flight recharge work to settle. */
    val pendingWipe: Flow<Boolean> = dataStore.data
        .map { it[Keys.PENDING_WIPE] ?: false }

    /** Survives the wipe so the sign-in screen can explain why local data was erased. */
    val wipeReason: Flow<String?> = dataStore.data
        .map { it[Keys.WIPE_REASON] }

    override val overlayEnabled: Flow<Boolean> = dataStore.data
        .map { it[Keys.OVERLAY_ENABLED] ?: true }

    override val overlayCountdownSeconds: Flow<Int> = dataStore.data
        .map { it[Keys.OVERLAY_COUNTDOWN_SECONDS] ?: DEFAULT_OVERLAY_COUNTDOWN_SECONDS }

    override val autoRetryAfterCallInterrupt: Flow<Boolean> = dataStore.data
        .map { it[Keys.AUTO_RETRY_AFTER_CALL_INTERRUPT] ?: false }

    override suspend fun setMasterSwitch(enabled: Boolean) {
        dataStore.edit { it[Keys.MASTER_SWITCH] = enabled }
    }

    suspend fun setAmtelPin(pin: String) {
        dataStore.edit { it[Keys.AMTEL_PIN] = encryptPin(pin) }
    }

    suspend fun setAppLockPin(pin: String) {
        dataStore.edit { it[Keys.APP_LOCK_PIN] = encryptPin(pin) }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setAppLockBiometrics(enabled: Boolean) {
        dataStore.edit { it[Keys.APP_LOCK_BIOMETRICS] = enabled }
    }

    suspend fun setAppLockTimeoutMs(timeoutMs: Long) {
        dataStore.edit {
            it[Keys.APP_LOCK_TIMEOUT_MS] =
                timeoutMs.coerceIn(MIN_APP_LOCK_TIMEOUT_MS, MAX_APP_LOCK_TIMEOUT_MS)
        }
    }

    suspend fun setAmtelSubscriptionId(id: Int) {
        dataStore.edit {
            it[Keys.AMTEL_SUBSCRIPTION_ID] = id
            it[Keys.AMTEL_SIM_NOT_ON_DEVICE] = false
        }
    }

    suspend fun setAmtelSimNotOnDevice(notOnDevice: Boolean) {
        dataStore.edit {
            it[Keys.AMTEL_SIM_NOT_ON_DEVICE] = notOnDevice
            if (notOnDevice) it[Keys.AMTEL_SUBSCRIPTION_ID] = -1
        }
    }

    suspend fun setPaymentSmsSubscriptionId(id: Int) {
        dataStore.edit {
            it[Keys.PAYMENT_SMS_SUBSCRIPTION_ID] = id
            it[Keys.PAYMENT_SMS_SOURCE_CONFIGURED] = true
        }
    }

    /**
     * Applies the first-run default exactly once. An existing saved source (including one from
     * before the configured flag existed) is never overwritten.
     */
    suspend fun ensurePaymentSmsSourceDefault(defaultId: Int) {
        dataStore.edit { preferences ->
            val alreadyConfigured = preferences[Keys.PAYMENT_SMS_SOURCE_CONFIGURED]
                ?: (preferences[Keys.PAYMENT_SMS_SUBSCRIPTION_ID] != null)
            if (!alreadyConfigured) {
                preferences[Keys.PAYMENT_SMS_SUBSCRIPTION_ID] = defaultId
                preferences[Keys.PAYMENT_SMS_SOURCE_CONFIGURED] = true
            }
        }
    }

    override suspend fun setLatestEvcBalance(balance: Double) {
        dataStore.edit { it[Keys.LATEST_EVC_BALANCE] = balance }
    }

    suspend fun setUssdDelayMs(delay: Int) {
        dataStore.edit { it[Keys.USSD_DELAY_MS] = delay }
    }

    suspend fun setExternalReviewWindowMs(windowMs: Int) {
        dataStore.edit { it[Keys.EXTERNAL_REVIEW_WINDOW_MS] = windowMs.coerceIn(MIN_EXTERNAL_REVIEW_WINDOW_MS, MAX_EXTERNAL_REVIEW_WINDOW_MS) }
    }

    suspend fun setAutoRetryAfterCallInterrupt(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_RETRY_AFTER_CALL_INTERRUPT] = enabled }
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

    suspend fun setOverlayCountdownSeconds(seconds: Int) {
        val allowed = seconds.takeIf { it in OVERLAY_COUNTDOWN_OPTIONS_SECONDS }
            ?: DEFAULT_OVERLAY_COUNTDOWN_SECONDS
        dataStore.edit { it[Keys.OVERLAY_COUNTDOWN_SECONDS] = allowed }
    }

    suspend fun setPendingWipe(pending: Boolean) {
        dataStore.edit {
            if (pending) it[Keys.PENDING_WIPE] = true else it.remove(Keys.PENDING_WIPE)
        }
    }

    suspend fun setWipeReason(reason: String?) {
        dataStore.edit {
            if (reason == null) it.remove(Keys.WIPE_REASON) else it[Keys.WIPE_REASON] = reason
        }
    }

    /** Removes every stored setting, including PINs, SIM choice, and sender lists. */
    suspend fun clearAll() {
        dataStore.edit { it.clear() }
    }

    private fun parseSenderList(saved: String?, default: List<String>): List<String> {
        val value = saved?.takeIf { it.isNotBlank() }
        return value?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: default
    }

    private fun encryptPin(pin: String): String {
        val cipher = Cipher.getInstance(PIN_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, pinKey())
        val encrypted = cipher.doFinal(pin.toByteArray(Charsets.UTF_8))
        return ENCRYPTED_PIN_PREFIX + Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    private fun decryptPin(value: String): String? {
        if (value.isEmpty()) return ""
        if (!value.startsWith(ENCRYPTED_PIN_PREFIX)) return value

        // A lost or invalid keystore key is reported as null, never as an empty PIN: the
        // app lock must stay engaged and only a genuinely empty stored PIN may unlock.
        return runCatching {
            val bytes = Base64.decode(value.removePrefix(ENCRYPTED_PIN_PREFIX), Base64.NO_WRAP)
            val buffer = ByteBuffer.wrap(bytes)
            val iv = ByteArray(GCM_IV_LENGTH).also(buffer::get)
            val encrypted = ByteArray(buffer.remaining()).also(buffer::get)
            val cipher = Cipher.getInstance(PIN_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, pinKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun pinKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(PIN_KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                PIN_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    enum class ThemeMode {
        LIGHT, DARK, SYSTEM
    }

    companion object {
        private const val ANDROID_KEY_STORE = "AndroidKeyStore"
        internal const val PIN_KEY_ALIAS = "casri_amtel_pin_v1"
        /** Keeps the lock engaged when a stored app-lock PIN cannot be decrypted. */
        const val APP_LOCK_PIN_UNREADABLE = "app-lock-pin-unreadable"
        private const val PIN_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val ENCRYPTED_PIN_PREFIX = "encrypted:v1:"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_LENGTH_BITS = 128

        const val PAYMENT_SMS_NOT_ON_DEVICE = PaymentSmsSource.NOT_ON_DEVICE
        const val PAYMENT_SMS_BOTH_SIMS = PaymentSmsSource.BOTH_SIMS
        const val DEFAULT_EXTERNAL_REVIEW_WINDOW_MS = 30 * 60 * 1000
        const val MIN_EXTERNAL_REVIEW_WINDOW_MS = 5 * 60 * 1000
        const val MAX_EXTERNAL_REVIEW_WINDOW_MS = 60 * 60 * 1000
        const val DEFAULT_APP_LOCK_TIMEOUT_MS = 2 * 60 * 1000L
        const val MIN_APP_LOCK_TIMEOUT_MS = 30 * 1000L
        const val MAX_APP_LOCK_TIMEOUT_MS = 30 * 60 * 1000L
        val APP_LOCK_TIMEOUT_OPTIONS_MS = listOf(
            30 * 1000L,
            60 * 1000L,
            2 * 60 * 1000L,
            5 * 60 * 1000L,
            10 * 60 * 1000L,
            30 * 60 * 1000L
        )
        const val DEFAULT_OVERLAY_COUNTDOWN_SECONDS = 10
        val OVERLAY_COUNTDOWN_OPTIONS_SECONDS = listOf(0, 5, 10)
        val DEFAULT_SAHAL = listOf("898")
        val DEFAULT_MYCASH = listOf("MYCASH")
        val DEFAULT_AMTEL_CONFIRM = listOf("913")
        val DEFAULT_EVC = listOf("192", "EVCPlus", "EVC PLUS")
    }
}
