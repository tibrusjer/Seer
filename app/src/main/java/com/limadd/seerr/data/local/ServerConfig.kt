package com.limadd.seerr.data.local

import com.limadd.seerr.data.model.ServerType
import com.squareup.moshi.JsonClass

/**
 * A server profile and how the user signed in to it: with an API key, a Plex token or a username.
 */
@JsonClass(generateAdapter = true)
data class ServerConfig(
    val serverUrl: String = "",
    val apiKey: String = "",
    val plexToken: String? = null,
    val serverType: ServerType = ServerType.SEERR,
    val userName: String? = null,
    val id: String = DEFAULT_PROFILE_ID,
    val name: String = "",
    val fallbackUrl: String = ""
) {
    /** Checks whether a server and a way to sign in to it are configured. */
    val isValid: Boolean
        get() = serverUrl.isNotBlank() && (apiKey.isNotBlank() || !plexToken.isNullOrBlank() || !userName.isNullOrBlank())

    /** Formats the primary server URL to ensure it has HTTP/HTTPS scheme and trailing slash. */
    val formattedBaseUrl: String
        get() = serverUrl.formatBaseUrl() ?: "http://localhost/"

    /** Formats the optional remote/fallback URL, or null when unset. */
    val formattedFallbackUrl: String?
        get() = fallbackUrl.formatBaseUrl()

    val displayName: String
        get() = name.ifBlank {
            serverUrl.removePrefix("https://").removePrefix("http://").trimEnd('/')
                .ifBlank { serverType.displayName }
        }

    companion object {
        const val DEFAULT_PROFILE_ID = "default"

        private fun String.formatBaseUrl(): String? {
            var url = trim()
            if (url.isBlank()) return null
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                url = "http://$url"
            }
            if (!url.endsWith("/")) {
                url = "$url/"
            }
            return url
        }
    }
}
