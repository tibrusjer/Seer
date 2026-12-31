package com.limadd.seerr.data.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PersonCreditsResponse(
    val id: Int? = null,
    val cast: List<MediaResult> = emptyList()
)
