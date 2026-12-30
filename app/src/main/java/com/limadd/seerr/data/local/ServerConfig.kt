package com.limadd.seerr.data.local

/**
 * Server configuration model containing host URL, API Key, optional Plex token, and optional FCM token.
 */
data class ServerConfig(
    val serverUrl: String = "",
    val apiKey: String = "",
    val plexToken: String? = null,
    val fcmToken: String? = null
) {
    /**
     * Alias for plexToken.
     */
    val plexAuthToken: String?
        get() = plexToken

    /**
     * Checks whether server URL and either API key or Plex token are configured.
     */
    val isValid: Boolean
        get() = serverUrl.isNotBlank() && (apiKey.isNotBlank() || !plexToken.isNullOrBlank())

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
