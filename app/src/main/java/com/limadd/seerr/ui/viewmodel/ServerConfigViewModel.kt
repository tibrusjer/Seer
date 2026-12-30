package com.limadd.seerr.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.limadd.seerr.data.repository.SeerrRepository
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.ServerConfigUiState
import com.limadd.seerr.ui.state.TestConnectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ServerConfigViewModel(
    private val repository: SeerrRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ServerConfigUiState())
    val uiState: StateFlow<ServerConfigUiState> = _uiState.asStateFlow()

    init {
        observeServerConfig()
    }

    private fun observeServerConfig() {
        viewModelScope.launch {
            repository.serverConfig.collect { config ->
                _uiState.update { currentState ->
                    currentState.copy(
                        serverUrl = config.serverUrl,
                        apiKey = config.apiKey,
                        fcmToken = config.fcmToken,
                        isConfigured = config.isValid,
                        connectionStatus = if (config.isValid) ConnectionStatus.CONNECTED else ConnectionStatus.UNCONFIGURED
                    )
                }
            }
        }
    }

    fun updateServerUrl(url: String) {
        _uiState.update { it.copy(serverUrl = url, errorMessage = null) }
    }

    fun updateApiKey(apiKey: String) {
        _uiState.update { it.copy(apiKey = apiKey, errorMessage = null) }
    }

    fun testConnection() {
        val currentUrl = _uiState.value.serverUrl
        val currentApiKey = _uiState.value.apiKey

        if (currentUrl.isBlank() || currentApiKey.isBlank()) {
            val errorMsg = "Server URL and API Key are required"
            _uiState.update {
                it.copy(
                    testConnectionState = TestConnectionState.Error(errorMsg),
                    errorMessage = errorMsg
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                testConnectionState = TestConnectionState.Testing,
                connectionStatus = ConnectionStatus.TESTING,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            val result = repository.testConnection(currentUrl, currentApiKey)
            result.fold(
                onSuccess = { user ->
                    _uiState.update {
                        it.copy(
                            testConnectionState = TestConnectionState.Success(user),
                            connectionStatus = ConnectionStatus.CONNECTED,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { throwable ->
                    val msg = throwable.message ?: "Failed to connect to server"
                    _uiState.update {
                        it.copy(
                            testConnectionState = TestConnectionState.Error(msg),
                            connectionStatus = ConnectionStatus.ERROR,
                            errorMessage = msg
                        )
                    }
                }
            )
        }
    }

    fun saveServerConfig(onSuccess: (() -> Unit)? = null) {
        val currentUrl = _uiState.value.serverUrl
        val currentApiKey = _uiState.value.apiKey

        if (currentUrl.isBlank() || currentApiKey.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Server URL and API Key are required") }
            return
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            repository.saveServerConfig(currentUrl, currentApiKey)
            _uiState.update {
                it.copy(
                    isSaving = false,
                    saveSuccess = true,
                    isConfigured = true,
                    connectionStatus = ConnectionStatus.CONNECTED
                )
            }
            onSuccess?.invoke()
        }
    }

    fun saveFcmToken(token: String) {
        viewModelScope.launch {
            repository.saveFcmToken(token)
            _uiState.update { it.copy(fcmToken = token) }
        }
    }

    fun clearServerConfig() {
        viewModelScope.launch {
            repository.clearServerConfig()
            _uiState.update {
                ServerConfigUiState(
                    serverUrl = "",
                    apiKey = "",
                    isConfigured = false,
                    connectionStatus = ConnectionStatus.UNCONFIGURED,
                    testConnectionState = TestConnectionState.Idle
                )
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}

class ServerConfigViewModelFactory(
    private val repository: SeerrRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ServerConfigViewModel::class.java)) {
            return ServerConfigViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
