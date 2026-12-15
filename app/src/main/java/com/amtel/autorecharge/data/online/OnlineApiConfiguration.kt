package com.amtel.autorecharge.data.online

object OnlineApiConfiguration {
    const val MISSING_URL_MESSAGE =
        "Online sync is not configured in this app build. Configure a publicly reachable ONLINE_API_BASE_URL and rebuild."

    fun missingUrlMessage(baseUrl: String): String? =
        MISSING_URL_MESSAGE.takeIf { baseUrl.isBlank() }
}
