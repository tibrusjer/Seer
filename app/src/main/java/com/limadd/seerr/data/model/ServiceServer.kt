package com.limadd.seerr.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ServiceServer(
    val id: Int,
    val name: String = "",
    @param:Json(name = "is4k") val is4k: Boolean = false,
    @param:Json(name = "isDefault") val isDefault: Boolean = false
)

@JsonClass(generateAdapter = true)
data class ServiceProfile(
    val id: Int,
    val name: String = ""
)

@JsonClass(generateAdapter = true)
data class ServiceRootFolder(
    val id: Int? = null,
    val path: String = ""
)

@JsonClass(generateAdapter = true)
data class ServiceServerDetails(
    val server: ServiceServer,
    val profiles: List<ServiceProfile> = emptyList(),
    @param:Json(name = "rootFolders") val rootFolders: List<ServiceRootFolder> = emptyList()
)
