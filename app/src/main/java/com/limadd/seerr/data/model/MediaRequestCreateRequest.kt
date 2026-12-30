package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class MediaRequestCreateRequest(
    @param:Json(name = "mediaType") val mediaType: String,
    @param:Json(name = "mediaId") val mediaId: Int,
    @param:Json(name = "tvdbId") val tvdbId: Int? = null,
    @param:Json(name = "seasons") val seasons: List<Int>? = null,
    @param:Json(name = "is4k") val is4k: Boolean? = false,
    @param:Json(name = "serverId") val serverId: Int? = null,
    @param:Json(name = "profileId") val profileId: Int? = null,
    @param:Json(name = "rootFolder") val rootFolder: String? = null,
    @param:Json(name = "languageProfileId") val languageProfileId: Int? = null
)
