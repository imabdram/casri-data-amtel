package com.amtel.autorecharge.data.online

object OnlineApiConfiguration {
    const val MISSING_URL_MESSAGE =
        "Online sync is not set up for this build."

    fun missingUrlMessage(baseUrl: String): String? =
        MISSING_URL_MESSAGE.takeIf { baseUrl.isBlank() }
}
