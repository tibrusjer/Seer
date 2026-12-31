package com.limadd.seerr.ui.state

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.data.model.User

/** The lists of requests, with the name Seerr's API uses for each. */
enum class RequestFilter(val label: String, val apiValue: String) {
    PENDING("Pending", "pending"),

    /** Approved, but not in the library yet. */
    APPROVED("Approved", "processing"),
    AVAILABLE("Available", "available"),
    DECLINED("Declined", "declined"),
    ALL("All", "all")
}

enum class RequestDecision(val resultingStatus: RequestStatus) {
    APPROVE(RequestStatus.APPROVED),
    DECLINE(RequestStatus.DECLINED),
    CANCEL(RequestStatus.UNKNOWN)
}

/** A decision that can still be undone, because the server hasn't been told yet. */
data class HeldDecision(
    val request: MediaRequest,
    val decision: RequestDecision,
    val reason: String? = null
)

/**
 * Reactive UI state for the main requests list screen and general application state.
 */
data class MainUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val requests: List<MediaRequest> = emptyList(),
    val pendingCount: Int = 0,
    val serverConfig: ServerConfig = ServerConfig(),
    val connectionStatus: ConnectionStatus = ConnectionStatus.UNCONFIGURED,
    val error: String? = null,
    val currentUser: User? = null,
    val heldDecision: HeldDecision? = null,
    val highlightedRequestId: Int? = null,
    val filter: RequestFilter = RequestFilter.PENDING
) {
    /** Everyone else sees only their own requests. */
    val canManageRequests: Boolean
        get() = currentUser?.canManageRequests == true

    /** The held request leaves the list right away. */
    val visibleRequests: List<MediaRequest>
        get() = requests.filter { it.id != heldDecision?.request?.id }

    val visiblePendingCount: Int
        get() = (pendingCount - if (heldDecision?.request?.statusEnum == RequestStatus.PENDING) 1 else 0)
            .coerceAtLeast(0)

    fun canCancel(request: MediaRequest): Boolean =
        request.statusEnum == RequestStatus.PENDING &&
            (canManageRequests || request.requestedBy?.id == currentUser?.id)
}
