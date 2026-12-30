package com.limadd.seerr.ui.state

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.MediaRequest

/**
 * Reactive UI state for the main requests list screen and general application state.
 */
data class MainUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val requests: List<MediaRequest> = emptyList(),
    val pendingCount: Int = 0,
    val serverConfig: ServerConfig = ServerConfig(),
    val connectionStatus: ConnectionStatus = ConnectionStatus.UNCONFIGURED,
    val error: String? = null,
    val actionStates: Map<Int, RequestItemActionState> = emptyMap(),
    val highlightedRequestId: Int? = null,
    val filter: String = "pending"
)
