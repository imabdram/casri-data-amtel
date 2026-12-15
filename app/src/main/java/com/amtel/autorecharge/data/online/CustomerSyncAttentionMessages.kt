package com.amtel.autorecharge.data.online

internal object CustomerSyncAttentionMessages {
    const val DEVICE_UNAVAILABLE_CODE = "device_unavailable"
    const val DEVICE_REVOKED =
        "This device was revoked or is no longer registered. Sign in again to register this phone."

    fun forCode(code: String?): String =
        if (code == DEVICE_UNAVAILABLE_CODE) DEVICE_REVOKED
        else "Sync needs attention. Sign in again or register this phone, then retry."
}
