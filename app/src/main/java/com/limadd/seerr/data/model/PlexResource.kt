package com.limadd.seerr.data.model

import com.squareup.moshi.JsonClass

/**
 * A device on the user's Plex account (https://plex.tv/api/v2/resources).
 */
@JsonClass(generateAdapter = true)
data class PlexResource(
    val name: String? = null,
    val provides: String? = null,
    val connections: List<PlexConnection>? = null
) {
    val isServer: Boolean
        get() = provides.orEmpty().split(',').any { it.trim() == "server" }
}

@JsonClass(generateAdapter = true)
data class PlexConnection(
    val address: String? = null
)

/**
 * Home network addresses of the user's Plex servers, where Seerr is likely to run as well.
 * Public addresses are left out so the Plex token is never sent unencrypted over the internet.
 */
fun List<PlexResource>.localServerHosts(): List<String> =
    filter { it.isServer }
        .flatMap { it.connections.orEmpty() }
        .mapNotNull { it.address }
        .filter { PRIVATE_IPV4.matches(it) }
        .distinct()

private val PRIVATE_IPV4 =
    Regex("""(10\.\d{1,3}|192\.168|172\.(1[6-9]|2\d|3[01]))\.\d{1,3}\.\d{1,3}""")
