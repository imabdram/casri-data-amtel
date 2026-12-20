package com.amtel.autorecharge.data.online

import com.amtel.autorecharge.domain.repository.SyncAttentionKind

/** A needs-attention reason that the repository can keep across attempts and the UI can act on. */
internal data class SyncAttention(
    val kind: SyncAttentionKind,
    val message: String
)

internal object CustomerSyncAttentionMessages {
    const val DEVICE_UNAVAILABLE_CODE = "device_unavailable"
    const val DEVICE_REVOKED_CODE = "device_revoked"
    const val AUTHENTICATION_REQUIRED_CODE = "authentication_required"
    const val ACCOUNT_SUSPENDED_CODE = "account_suspended"
    const val ACCOUNT_ACCESS_DENIED_CODE = "account_access_denied"
    const val ACCOUNT_INACTIVE_CODE = "account_inactive"
    const val PASSWORD_CHANGE_REQUIRED_CODE = "password_change_required"
    const val INVALID_REQUEST_CODE = "invalid_request"
    const val INVALID_EVENT_CODE = "invalid_event"

    const val DEVICE_REVOKED =
        "This device was revoked or is no longer registered. Register this phone from Account, or sign in again."
    const val DEVICE_REMOVED =
        "This phone was removed from the account. Automatic recharge stopped, and local data is erased once in-flight recharges settle. An administrator must authorize this phone again before it can sync."
    const val AUTHENTICATION_REQUIRED =
        "Your sign-in expired. Sign in again from Account. Saved changes stay on this phone."
    const val ACCOUNT_ACCESS =
        "This account is suspended or unavailable. Contact an administrator; signing in again will not fix it."
    const val PASSWORD_CHANGE_REQUIRED =
        "Change your password in Account before sync can continue."
    const val INVALID_REQUEST =
        "The server could not accept this sync request. Update the app if one is available, then retry. Saved changes are kept."
    const val CONFIGURATION =
        "Online sync is not configured in this app build."

    /**
     * Maps a server error to a specific reason. [statusCode] is the fallback when an older
     * server omits a machine-readable `code`.
     */
    fun forCode(code: String?, statusCode: Int? = null): SyncAttention = when (code) {
        DEVICE_REVOKED_CODE -> SyncAttention(SyncAttentionKind.DEVICE, DEVICE_REMOVED)
        DEVICE_UNAVAILABLE_CODE -> SyncAttention(SyncAttentionKind.DEVICE, DEVICE_REVOKED)
        ACCOUNT_SUSPENDED_CODE, ACCOUNT_ACCESS_DENIED_CODE, ACCOUNT_INACTIVE_CODE ->
            SyncAttention(SyncAttentionKind.ACCOUNT_ACCESS, ACCOUNT_ACCESS)
        PASSWORD_CHANGE_REQUIRED_CODE ->
            SyncAttention(SyncAttentionKind.PASSWORD_CHANGE, PASSWORD_CHANGE_REQUIRED)
        INVALID_REQUEST_CODE ->
            SyncAttention(SyncAttentionKind.INVALID_REQUEST, INVALID_REQUEST)
        AUTHENTICATION_REQUIRED_CODE ->
            SyncAttention(SyncAttentionKind.AUTHENTICATION, AUTHENTICATION_REQUIRED)
        else -> when (statusCode) {
            409 -> SyncAttention(SyncAttentionKind.DEVICE, DEVICE_REVOKED)
            403 -> SyncAttention(SyncAttentionKind.ACCOUNT_ACCESS, ACCOUNT_ACCESS)
            400 -> SyncAttention(SyncAttentionKind.INVALID_REQUEST, INVALID_REQUEST)
            else -> SyncAttention(SyncAttentionKind.AUTHENTICATION, AUTHENTICATION_REQUIRED)
        }
    }

    fun configuration(message: String) = SyncAttention(SyncAttentionKind.CONFIGURATION, message)
}
