package com.limadd.seerr.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

class MainViewModel(
    private val repository: SeerrRepository,
    // Outlives the view model, so a decision still reaches the server when the app is closed
    private val decisionScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var undoJob: Job? = null

    /** Decisions on their way to the server. Lists loaded meanwhile may not include them yet. */
    private val decisionsInFlight = mutableMapOf<Int, RequestDecision>()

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
                        highlightedRequestId = it.highlightedRequestId
                    )
                }
                if (config.isValid) loadRequests() else loadJob?.cancel()
            }
        }
    }

    fun checkConnection() {
        val config = _uiState.value.serverConfig
        if (!config.isValid) {
            _uiState.update { it.copy(connectionStatus = ConnectionStatus.UNCONFIGURED) }
            return
        }

        _uiState.update { it.copy(connectionStatus = ConnectionStatus.TESTING) }
        viewModelScope.launch {
            val result = repository.testConnection(config.serverUrl, config.apiKey, config.plexToken)
            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(connectionStatus = ConnectionStatus.CONNECTED, error = null) }
                },
                onFailure = { throwable ->
                    val msg = throwable.message ?: "Server connection failed"
                    _uiState.update { it.copy(connectionStatus = ConnectionStatus.DISCONNECTED, error = msg) }
                }
            )
        }
    }

    fun refreshRequests() {
        _uiState.update { it.copy(isRefreshing = true) }
        loadRequests()
    }

    fun selectFilter(filter: RequestFilter) {
        if (filter == _uiState.value.filter) return
        _uiState.update { it.copy(filter = filter, requests = emptyList(), highlightedRequestId = null) }
        loadRequests()
    }

    private fun loadRequests() {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = true) }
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
                take = MAX_REQUESTS,
                filter = _uiState.value.filter.apiValue,
                requestedBy = user.id.takeUnless { user.canManageRequests }
            ).map { repository.withMediaDetails(it) }
            val pendingCount = if (user.canManageRequests) {
                repository.getRequestCount().getOrNull()?.pending
            } else {
                0
            }

            requests.fold(
                onSuccess = { showRequests(it, pendingCount) },
                onFailure = { showLoadError(it) }
            )
        }
    }

    private fun showRequests(loaded: List<MediaRequest>, pendingCount: Int?) {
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
                requests = requests,
                pendingCount = pendingCount?.let { (it - undecided).coerceAtLeast(0) } ?: state.pendingCount,
                connectionStatus = ConnectionStatus.CONNECTED
            )
        }
    }

    private fun showLoadError(error: Throwable) {
        _uiState.update {
            it.copy(
                isLoading = false,
                isRefreshing = false,
                connectionStatus = ConnectionStatus.ERROR,
                error = error.message ?: "Failed to load requests"
            )
        }
    }

    fun approveRequest(requestId: Int) = decide(requestId, RequestDecision.APPROVE)

    fun declineRequest(requestId: Int) = decide(requestId, RequestDecision.DECLINE)

    /** Seerr can't take a decision back, so it is only sent once the time to undo has passed. */
    private fun decide(requestId: Int, decision: RequestDecision) {
        val state = _uiState.value
        val request = state.visibleRequests.find { it.id == requestId } ?: return
        if (!state.canManageRequests || request.statusEnum != RequestStatus.PENDING) return

        sendHeldDecision()
        _uiState.update {
            it.copy(
                heldDecision = HeldDecision(request, decision),
                highlightedRequestId = it.highlightedRequestId.takeIf { id -> id != requestId }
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
        val (request, decision) = _uiState.value.heldDecision ?: return
        decisionsInFlight[request.id] = decision
        _uiState.update {
            it.copy(
                heldDecision = null,
                requests = it.requests.withDecision(request.id, decision, it.filter),
                pendingCount = (it.pendingCount - 1).coerceAtLeast(0)
            )
        }

        decisionScope.launch {
            val result = when (decision) {
                RequestDecision.APPROVE -> repository.approveRequest(request.id)
                RequestDecision.DECLINE -> repository.declineRequest(request.id)
            }
            decisionsInFlight.remove(request.id)
            result.onFailure { error ->
                _uiState.update { state ->
                    state.copy(error = "${request.title}: ${error.message ?: "The decision wasn't saved"}")
                }
                // It may still be pending, or someone else may have been faster
                loadRequests()
            }
        }
        undoJob?.cancel()
    }

    override fun onCleared() {
        sendHeldDecision()
    }

    private fun List<MediaRequest>.withDecision(
        requestId: Int,
        decision: RequestDecision,
        filter: RequestFilter
    ): List<MediaRequest> = if (filter == RequestFilter.PENDING) {
        filter { it.id != requestId }
    } else {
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
        const val MAX_REQUESTS = 50
        val UNDO_TIME = 5.seconds
    }
}

class MainViewModelFactory(
    private val repository: SeerrRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
