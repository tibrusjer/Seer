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
    val displayName: String
        get() = when {
            !username.isNullOrBlank() -> username
            !plexUsername.isNullOrBlank() -> plexUsername
            !email.isNullOrBlank() -> email.substringBefore("@")
            else -> "User #$id"
        }
}
