package com.limadd.seerr.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object RequestsListKey : NavKey

@Serializable
data object ServerConfigKey : NavKey

@Serializable
data class RequestDetailKey(val requestId: Int) : NavKey
