package com.amtel.autorecharge.data.online

import android.app.Application
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.nio.ByteBuffer
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

data class OnlineSession(
    val sessionCookies: String,
    val accountId: String,
    val username: String,
    val email: String,
    val deviceId: String = "",
    val passwordChangeRequired: Boolean = false,
    val fullName: String = ""
)

@Singleton
class OnlineSessionStore @Inject constructor(
    @ApplicationContext private val application: android.content.Context
) {
    private val preferences = application.getSharedPreferences("online_account", Application.MODE_PRIVATE)
    private val _session = MutableStateFlow(readStored())
    internal val session: StateFlow<OnlineSession?> = _session
    private val _signedIn = MutableStateFlow(_session.value != null)
    val signedIn: StateFlow<Boolean> = _signedIn

    @Synchronized
    fun get(): OnlineSession? = _session.value

    @Synchronized
    fun save(session: OnlineSession) {
        val plain = listOf(session.sessionCookies, session.accountId, session.username, session.email, session.deviceId, session.passwordChangeRequired.toString(), session.fullName).joinToString("\n")
        preferences.edit().putString(KEY_SESSION, encrypt(plain)).commit()
        _session.value = session
        _signedIn.value = true
    }

    @Synchronized
    fun clear() {
        preferences.edit().remove(KEY_SESSION).commit()
        _session.value = null
        _signedIn.value = false
    }

    @Synchronized
    fun installationId(): String {
        preferences.getString(KEY_INSTALLATION_ID, null)?.let { return it }
        val created = UUID.randomUUID().toString()
        preferences.edit().putString(KEY_INSTALLATION_ID, created).commit()
        return created
    }

    private fun readStored(): OnlineSession? {
        val encrypted = preferences.getString(KEY_SESSION, null) ?: return null
        return runCatching {
            val fields = decrypt(encrypted).split('\n', limit = 7)
            if (fields.size < 4 || fields.take(4).any { it.isBlank() }) return null
            OnlineSession(fields[0], fields[1], fields[2], fields[3], fields.getOrElse(4) { "" }, fields.getOrElse(5) { "false" }.toBoolean(), fields.getOrElse(6) { "" })
        }.getOrNull()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        val buffer = ByteBuffer.wrap(bytes)
        val iv = ByteArray(12).also(buffer::get)
        val encrypted = ByteArray(buffer.remaining()).also(buffer::get)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        internal const val KEY_ALIAS = "casri_online_session_v1"
        private const val KEY_SESSION = "encrypted_session"
        private const val KEY_INSTALLATION_ID = "installation_id"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
