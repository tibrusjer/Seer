package com.limadd.seerr.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.limadd.seerr.data.local.WidgetRequestItem
import com.limadd.seerr.data.local.WidgetSnapshot
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.data.repository.SeerrRepository
import com.limadd.seerr.data.repository.withMediaDetails
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.HeldDecision
import com.limadd.seerr.ui.state.MainUiState
import com.limadd.seerr.ui.state.RequestDecision
import com.limadd.seerr.ui.state.RequestFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

class MainViewModel(
    private val repository: SeerrRepository,
    // Outlives the view model, so a decision still reaches the server when the app is closed
    private val decisionScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val onWidgetSnapshotUpdated: (suspend () -> Unit)? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null
    private var undoJob: Job? = null

    /** Decisions on their way to the server. Lists loaded meanwhile may not include them yet. */
    private val decisionsInFlight = mutableMapOf<Int, RequestDecision>()
    private val decisionJobs = mutableListOf<Job>()

    init {
        observeServerConfig()
        viewModelScope.launch {
            repository.requestChanges.collect {
                if (_uiState.value.serverConfig.isValid) loadRequests()
            }
        }
    }

    private fun observeServerConfig() {
        viewModelScope.launch {
            repository.serverConfig.collect { config ->
                // Another account means other requests and other permissions
                _uiState.update {
                    MainUiState(
                        serverConfig = config,
                        connectionStatus = if (config.isValid) ConnectionStatus.CONNECTED else ConnectionStatus.UNCONFIGURED,
                        highlightedRequestId = it.highlightedRequestId,
                        // A decision for the previous server may just have failed
                        error = it.error
                    )
                }
                if (config.isValid) {
                    loadRequests()
                } else {
                    loadJob?.cancel()
                    loadMoreJob?.cancel()
                    persistWidgetSnapshot(MainUiState(serverConfig = config))
                }
            }
        }
    }

    fun refreshRequests() {
        _uiState.update { it.copy(isRefreshing = true) }
        loadRequests()
    }

    fun selectFilter(filter: RequestFilter) {
        if (filter == _uiState.value.filter) return
        _uiState.update {
            it.copy(
                filter = filter,
                requests = emptyList(),
                hasMore = false,
                isLoadingMore = false,
                highlightedRequestId = null
            )
        }
        loadRequests()
    }

    private fun loadRequests() {
        loadJob?.cancel()
        loadMoreJob?.cancel()
        _uiState.update { it.copy(isLoading = true, isLoadingMore = false) }
        loadJob = viewModelScope.launch {
            val user = _uiState.value.currentUser ?: repository.getCurrentUser().getOrElse {
                showLoadError(it)
                return@launch
            }.also { user ->
                _uiState.update {
                    it.copy(
                        currentUser = user,
                        // Your own requests matter most after they were handled
                        filter = if (user.canManageRequests) RequestFilter.PENDING else RequestFilter.ALL
                    )
                }
            }

            val requests = repository.getAllRequests(
                take = PAGE_SIZE,
                skip = 0,
                filter = _uiState.value.filter.apiValue,
                requestedBy = user.id.takeUnless { user.canManageRequests }
            ).map { repository.withMediaDetails(it) }
            val pendingCount = if (user.canManageRequests) {
                repository.getRequestCount().getOrNull()?.pending
            } else {
                0
            }

            requests.fold(
                onSuccess = { showRequests(it, pendingCount, hasMore = it.size >= PAGE_SIZE) },
                onFailure = { showLoadError(it) }
            )
        }
    }

    fun loadMoreRequests() {
        val state = _uiState.value
        val user = state.currentUser ?: return
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return

        val skip = state.requests.size
        _uiState.update { it.copy(isLoadingMore = true) }
        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            val result = repository.getAllRequests(
                take = PAGE_SIZE,
                skip = skip,
                filter = state.filter.apiValue,
                requestedBy = user.id.takeUnless { user.canManageRequests }
            ).map { repository.withMediaDetails(it) }

            result.fold(
                onSuccess = { page ->
                    _uiState.update { current ->
                        val merged = (current.requests + page).distinctBy { it.id }
                        val filtered = decisionsInFlight.entries.fold(merged) { list, (id, decision) ->
                            list.withDecision(id, decision, current.filter)
                        }
                        current.copy(
                            requests = filtered,
                            hasMore = page.size >= PAGE_SIZE,
                            isLoadingMore = false
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingMore = false,
                            error = error.message ?: "Failed to load more requests"
                        )
                    }
                }
            )
        }
    }

    private fun showRequests(loaded: List<MediaRequest>, pendingCount: Int?, hasMore: Boolean) {
        _uiState.update { state ->
            // A request opened from a notification stays, even if it isn't part of the current filter
            val highlighted = state.requests.find { it.id == state.highlightedRequestId }
                ?.takeIf { request -> loaded.none { it.id == request.id } }
            val undecided = decisionsInFlight.keys.count { id ->
                loaded.any { it.id == id && it.statusEnum == RequestStatus.PENDING }
            }
            val requests = decisionsInFlight.entries.fold(listOfNotNull(highlighted) + loaded) { list, (id, decision) ->
                list.withDecision(id, decision, state.filter)
            }
            state.copy(
                isLoading = false,
                isRefreshing = false,
                hasMore = hasMore,
                requests = requests,
                pendingCount = pendingCount?.let { (it - undecided).coerceAtLeast(0) } ?: state.pendingCount,
                connectionStatus = ConnectionStatus.CONNECTED
            )
        }
        persistWidgetSnapshot(_uiState.value)
    }

    private fun persistWidgetSnapshot(state: MainUiState) {
        // The widget always shows the same list, whatever filter is open in the app
        val widgetFilter = if (state.canManageRequests) RequestFilter.PENDING else RequestFilter.ALL
        if (state.serverConfig.isValid && state.filter != widgetFilter) return

        val snapshot = if (!state.serverConfig.isValid) {
            WidgetSnapshot(isConfigured = false)
        } else {
            WidgetSnapshot(
                isConfigured = true,
                canManage = state.canManageRequests,
                pendingCount = state.visiblePendingCount,
                items = state.visibleRequests.filter {
                    // A request opened from a notification can have another status
                    !state.canManageRequests || it.statusEnum == RequestStatus.PENDING
                }.take(3).map { request ->
                    WidgetRequestItem(
                        id = request.id,
                        title = request.title,
                        statusLabel = request.progress.label,
                        isPending = request.statusEnum == RequestStatus.PENDING
                    )
                },
                updatedAtMillis = System.currentTimeMillis()
            )
        }
        viewModelScope.launch {
            runCatching { repository.saveWidgetSnapshot(snapshot) }
            runCatching { onWidgetSnapshotUpdated?.invoke() }
        }
    }

    private fun showLoadError(error: Throwable) {
        _uiState.update {
            it.copy(
                isLoading = false,
                isRefreshing = false,
                isLoadingMore = false,
                connectionStatus = ConnectionStatus.ERROR,
                error = error.message ?: "Failed to load requests"
            )
        }
    }

    fun approveRequest(requestId: Int) = decide(requestId, RequestDecision.APPROVE)

    fun declineRequest(requestId: Int, reason: String? = null) = decide(requestId, RequestDecision.DECLINE, reason)

    fun cancelRequest(requestId: Int) {
        val state = _uiState.value
        val request = state.visibleRequests.find { it.id == requestId } ?: return
        if (!state.canCancel(request)) return
        holdDecision(request, RequestDecision.CANCEL, reason = null)
    }

    /** Seerr can't take a decision back, so it is only sent once the time to undo has passed. */
    private fun decide(requestId: Int, decision: RequestDecision, reason: String? = null) {
        val state = _uiState.value
        val request = state.visibleRequests.find { it.id == requestId } ?: return
        if (!state.canManageRequests || request.statusEnum != RequestStatus.PENDING) return
        holdDecision(request, decision, reason)
    }

    private fun holdDecision(request: MediaRequest, decision: RequestDecision, reason: String?) {
        sendHeldDecision()
        _uiState.update {
            it.copy(
                heldDecision = HeldDecision(request, decision, reason?.trim()?.ifEmpty { null }),
                highlightedRequestId = it.highlightedRequestId.takeIf { id -> id != request.id }
            )
        }
        undoJob = viewModelScope.launch {
            delay(UNDO_TIME)
            sendHeldDecision()
        }
    }

    fun undoDecision() {
        undoJob?.cancel()
        _uiState.update { it.copy(heldDecision = null) }
    }

    /** Sends the decision that is waiting to be undone, for example because the app is being closed. */
    fun sendHeldDecision() {
        val held = _uiState.value.heldDecision ?: return
        val request = held.request
        val decision = held.decision
        decisionsInFlight[request.id] = decision
        _uiState.update {
            it.copy(
                heldDecision = null,
                requests = it.requests.withDecision(request.id, decision, it.filter),
                pendingCount = (it.pendingCount - if (request.statusEnum == RequestStatus.PENDING) 1 else 0).coerceAtLeast(0)
            )
        }

        decisionJobs.removeAll { it.isCompleted }
        decisionJobs += decisionScope.launch {
            val result: Result<*> = when (decision) {
                RequestDecision.APPROVE -> repository.approveRequest(request.id)
                RequestDecision.DECLINE -> repository.declineRequest(request.id, held.reason)
                RequestDecision.CANCEL -> repository.deleteRequest(request.id)
            }
            decisionsInFlight.remove(request.id)
            result.onFailure { error ->
                _uiState.update { state ->
                    state.copy(error = "${request.title}: ${error.message ?: "The action wasn't saved"}")
                }
                // It may still be pending, or someone else may have been faster
                loadRequests()
            }
        }
        undoJob?.cancel()
    }

    /**
     * Sends the held decision and waits for the answer. Needed before the active server changes, since
     * the decision would otherwise be lost, or reach another server's request with the same id.
     */
    suspend fun finishDecisions() {
        sendHeldDecision()
        val isFinished = withTimeoutOrNull(DECISION_TIMEOUT) { decisionJobs.toList().joinAll() } != null
        if (isFinished) return
        decisionJobs.forEach { it.cancel() }
        decisionsInFlight.clear()
        _uiState.update { it.copy(error = "The server didn't answer. Your last decision may not be saved.") }
    }

    override fun onCleared() {
        sendHeldDecision()
    }

    private fun List<MediaRequest>.withDecision(
        requestId: Int,
        decision: RequestDecision,
        filter: RequestFilter
    ): List<MediaRequest> = when {
        decision == RequestDecision.CANCEL || filter == RequestFilter.PENDING ->
            filter { it.id != requestId }
        else ->
            map { if (it.id == requestId) it.copy(status = decision.resultingStatus.code) else it }
    }

    fun handleDeepLinkRequestId(requestId: Int) {
        if (requestId <= 0) return
        _uiState.update { it.copy(highlightedRequestId = requestId) }

        // Also when it is in the list, since a notification usually means that it changed
        viewModelScope.launch {
            val result = repository.getRequestById(requestId).map { repository.withMediaDetails(it) }
            result.onSuccess { singleRequest ->
                _uiState.update { currentState ->
                    val newList = listOf(singleRequest) + currentState.requests.filter { it.id != requestId }
                    currentState.copy(requests = newList)
                }
            }
        }
    }

    fun clearHighlightedRequestId() {
        _uiState.update { it.copy(highlightedRequestId = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private companion object {
        const val PAGE_SIZE = 25
        val UNDO_TIME = 5.seconds
        val DECISION_TIMEOUT = 10.seconds
    }
}

class MainViewModelFactory(
    private val repository: SeerrRepository,
    private val onWidgetSnapshotUpdated: (suspend () -> Unit)? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(repository, onWidgetSnapshotUpdated = onWidgetSnapshotUpdated) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
