package com.limadd.seerr.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.limadd.seerr.data.repository.SeerrRepository
import com.limadd.seerr.data.repository.withMediaDetails
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.MainUiState
import com.limadd.seerr.ui.state.RequestItemActionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: SeerrRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        observeServerConfig()
    }

    private fun observeServerConfig() {
        viewModelScope.launch {
            repository.serverConfig.collect { config ->
                val isConfigured = config.isValid
                val status = if (isConfigured) {
                    if (_uiState.value.connectionStatus == ConnectionStatus.UNCONFIGURED) {
                        ConnectionStatus.CONNECTED
                    } else {
                        _uiState.value.connectionStatus
                    }
                } else {
                    ConnectionStatus.UNCONFIGURED
                }

                _uiState.update { currentState ->
                    currentState.copy(
                        serverConfig = config,
                        connectionStatus = status
                    )
                }

                if (isConfigured) {
                    loadPendingRequests()
                }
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

    fun loadPendingRequests() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val requestsResult = repository.getPendingRequests().map { repository.withMediaDetails(it) }
            val countResult = repository.getRequestCount()

            var fetchedRequests = _uiState.value.requests
            var fetchedCount = _uiState.value.pendingCount
            var errorMsg: String? = null

            requestsResult.fold(
                onSuccess = { requests ->
                    fetchedRequests = requests
                    _uiState.update { it.copy(connectionStatus = ConnectionStatus.CONNECTED) }
                },
                onFailure = { throwable ->
                    errorMsg = throwable.message ?: "Failed to load pending requests"
                    _uiState.update { it.copy(connectionStatus = ConnectionStatus.ERROR) }
                }
            )

            countResult.onSuccess { countResp ->
                fetchedCount = countResp.pending
            }

            _uiState.update { currentState ->
                currentState.copy(
                    isLoading = false,
                    isRefreshing = false,
                    requests = fetchedRequests,
                    pendingCount = fetchedCount,
                    error = errorMsg
                )
            }
        }
    }

    fun loadDemoRequests() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = repository.getDemoRequests()
            result.fold(
                onSuccess = { demoRequests ->
                    _uiState.update { currentState ->
                        currentState.copy(
                            isLoading = false,
                            isRefreshing = false,
                            requests = demoRequests,
                            pendingCount = demoRequests.count { it.status == 1 },
                            connectionStatus = ConnectionStatus.CONNECTED,
                            highlightedRequestId = 104,
                            error = null
                        )
                    }
                },
                onFailure = { throwable ->
                    _uiState.update { it.copy(isLoading = false, error = throwable.message) }
                }
            )
        }
    }

    fun refreshPendingRequests() {
        _uiState.update { it.copy(isRefreshing = true, error = null) }
        viewModelScope.launch {
            val requestsResult = repository.getPendingRequests().map { repository.withMediaDetails(it) }
            val countResult = repository.getRequestCount()

            var fetchedRequests = _uiState.value.requests
            var fetchedCount = _uiState.value.pendingCount
            var errorMsg: String? = null

            requestsResult.fold(
                onSuccess = { requests ->
                    fetchedRequests = requests
                    _uiState.update { it.copy(connectionStatus = ConnectionStatus.CONNECTED) }
                },
                onFailure = { throwable ->
                    errorMsg = throwable.message ?: "Failed to refresh requests"
                }
            )

            countResult.onSuccess { countResp ->
                fetchedCount = countResp.pending
            }

            _uiState.update { currentState ->
                currentState.copy(
                    isLoading = false,
                    isRefreshing = false,
                    requests = fetchedRequests,
                    pendingCount = fetchedCount,
                    error = errorMsg
                )
            }
        }
    }

    fun approveRequest(requestId: Int) {
        updateActionState(requestId, RequestItemActionState.APPROVING)

        viewModelScope.launch {
            val result = repository.approveRequest(requestId)
            result.fold(
                onSuccess = {
                    _uiState.update { currentState ->
                        val updatedList = currentState.requests.map { req ->
                            if (req.id == requestId) {
                                req.copy(status = 2) // Approved status code
                            } else {
                                req
                            }
                        }
                        val updatedActionStates = currentState.actionStates.toMutableMap().apply {
                            put(requestId, RequestItemActionState.APPROVED)
                        }
                        val newPendingCount = (currentState.pendingCount - 1).coerceAtLeast(0)
                        currentState.copy(
                            requests = updatedList,
                            pendingCount = newPendingCount,
                            actionStates = updatedActionStates,
                            error = null
                        )
                    }
                },
                onFailure = { throwable ->
                    val msg = throwable.message ?: "Failed to approve request #$requestId"
                    updateActionState(requestId, RequestItemActionState.ERROR)
                    _uiState.update { it.copy(error = msg) }
                }
            )
        }
    }

    fun declineRequest(requestId: Int) {
        updateActionState(requestId, RequestItemActionState.DECLINING)

        viewModelScope.launch {
            val result = repository.declineRequest(requestId)
            result.fold(
                onSuccess = {
                    _uiState.update { currentState ->
                        val updatedList = currentState.requests.map { req ->
                            if (req.id == requestId) {
                                req.copy(status = 3) // Declined status code
                            } else {
                                req
                            }
                        }
                        val updatedActionStates = currentState.actionStates.toMutableMap().apply {
                            put(requestId, RequestItemActionState.DECLINED)
                        }
                        val newPendingCount = (currentState.pendingCount - 1).coerceAtLeast(0)
                        currentState.copy(
                            requests = updatedList,
                            pendingCount = newPendingCount,
                            actionStates = updatedActionStates,
                            error = null
                        )
                    }
                },
                onFailure = { throwable ->
                    val msg = throwable.message ?: "Failed to decline request #$requestId"
                    updateActionState(requestId, RequestItemActionState.ERROR)
                    _uiState.update { it.copy(error = msg) }
                }
            )
        }
    }

    fun handleDeepLinkRequestId(requestId: Int) {
        if (requestId <= 0) return
        _uiState.update { it.copy(highlightedRequestId = requestId) }

        val currentList = _uiState.value.requests
        val itemExists = currentList.any { it.id == requestId }
        if (!itemExists) {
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
    }

    fun clearHighlightedRequestId() {
        _uiState.update { it.copy(highlightedRequestId = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun updateActionState(requestId: Int, state: RequestItemActionState) {
        _uiState.update { currentState ->
            val updatedMap = currentState.actionStates.toMutableMap().apply {
                put(requestId, state)
            }
            currentState.copy(actionStates = updatedMap)
        }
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
