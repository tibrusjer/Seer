package com.limadd.seerr.data.local

/**
 * Server configuration model containing host URL, API Key, and optional FCM token.
 */
data class ServerConfig(
    val serverUrl: String = "",
    val apiKey: String = "",
    val fcmToken: String? = null
) {
    /**
     * Checks whether both server URL and API key are configured.
     */
    val isValid: Boolean
        get() = serverUrl.isNotBlank() && apiKey.isNotBlank()

    /**
     * Formats the server URL to ensure it has valid HTTP/HTTPS scheme and trailing slash.
     */
    val formattedBaseUrl: String
        get() {
            var url = serverUrl.trim()
            if (url.isBlank()) return "http://localhost/"
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                url = "http://$url"
            }
            if (!url.endsWith("/")) {
                url = "$url/"
            }
            return url
        }
}
