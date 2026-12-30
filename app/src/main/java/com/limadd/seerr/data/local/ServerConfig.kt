package com.limadd.seerr.data.local

import com.limadd.seerr.data.model.ServerType

/**
 * The server and how the user signed in to it: with an API key, a Plex token or a username.
 */
data class ServerConfig(
    val serverUrl: String = "",
    val apiKey: String = "",
    val plexToken: String? = null,
    val serverType: ServerType = ServerType.SEERR,
    val userName: String? = null
) {
    /**
     * Checks whether a server and a way to sign in to it are configured.
     */
    val isValid: Boolean
        get() = serverUrl.isNotBlank() && (apiKey.isNotBlank() || !plexToken.isNullOrBlank() || !userName.isNullOrBlank())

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
