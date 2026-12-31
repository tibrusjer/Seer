package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class User(
    @param:Json(name = "id") val id: Int = 0,
    @param:Json(name = "email") val email: String? = null,
    @param:Json(name = "username") val username: String? = null,
    @param:Json(name = "plexUsername") val plexUsername: String? = null,
    @param:Json(name = "avatar") val avatar: String? = null,
    @param:Json(name = "permissions") val permissions: Int? = null
) {
    val canManageRequests: Boolean
        get() = hasAnyPermission(MANAGE_REQUESTS)

    val canRequestAdvanced: Boolean
        get() = hasAnyPermission(REQUEST_ADVANCED or MANAGE_REQUESTS)

    /** True when the permissions are unknown, since the server has the last word anyway. */
    fun canRequest(mediaType: String, is4k: Boolean): Boolean {
        if (permissions == null) return true
        val isTv = mediaType == "tv"
        return if (is4k) {
            hasAnyPermission(REQUEST_4K or if (isTv) REQUEST_4K_TV else REQUEST_4K_MOVIE)
        } else {
            hasAnyPermission(REQUEST or if (isTv) REQUEST_TV else REQUEST_MOVIE)
        }
    }

    private fun hasAnyPermission(flags: Int): Boolean = (permissions ?: 0) and (ADMIN or flags) != 0

    /** Bit flags from Seerr. */
    companion object {
        const val ADMIN = 2
        const val MANAGE_REQUESTS = 16
        const val REQUEST = 32
        const val REQUEST_4K = 1024
        const val REQUEST_4K_MOVIE = 2048
        const val REQUEST_4K_TV = 4096
        const val REQUEST_ADVANCED = 8192
        const val REQUEST_MOVIE = 262144
        const val REQUEST_TV = 524288
    }

    val displayName: String
        get() = when {
            !username.isNullOrBlank() -> username
            !plexUsername.isNullOrBlank() -> plexUsername
            !email.isNullOrBlank() -> email.substringBefore("@")
            else -> "User #$id"
        }
}
