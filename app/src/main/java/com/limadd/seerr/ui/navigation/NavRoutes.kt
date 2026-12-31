package com.limadd.seerr.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object DiscoverKey : NavKey

@Serializable
data object MoviesKey : NavKey

@Serializable
data object TvKey : NavKey

@Serializable
data class MediaDetailsKey(val mediaId: Int, val mediaType: String) : NavKey

@Serializable
data class PersonCreditsKey(val personId: Int, val personName: String) : NavKey

@Serializable
data object RequestsListKey : NavKey

@Serializable
data object ServerConfigKey : NavKey

@Serializable
data class RequestDetailKey(val requestId: Int) : NavKey
