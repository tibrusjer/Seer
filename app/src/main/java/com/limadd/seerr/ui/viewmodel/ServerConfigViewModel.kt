package com.limadd.seerr.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.limadd.seerr.data.local.NewServer
import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.PlexPinResponse
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.data.repository.SeerrRepository
import com.limadd.seerr.ui.state.AlertStatus
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.PlexAuthState
import com.limadd.seerr.ui.state.ServerConfigUiState
import com.limadd.seerr.ui.state.TestConnectionState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

class ServerConfigViewModel(
    private val repository: SeerrRepository,
    /** Finishes what still has to reach the current server. */
    private val beforeAccountChange: suspend () -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(ServerConfigUiState())
    val uiState: StateFlow<ServerConfigUiState> = _uiState.asStateFlow()

    private var pinPollJob: Job? = null
    private var pinCheckJob: Job? = null
    private var alertStatusJob: Job? = null

    init {
        observeServerConfig()
        observeServerProfiles()
    }

    private fun observeServerConfig() {
        viewModelScope.launch {
            repository.serverConfig.collect { config ->
                _uiState.update { currentState ->
                    if (currentState.isAddingServer) {
                        currentState.copy(
                            activeProfileId = config.id,
                            isConfigLoaded = true,
                            isConfigured = config.isValid
                        )
                    } else {
                        currentState.showing(config)
                    }
                }
            }
        }
    }

    private fun ServerConfigUiState.showing(config: ServerConfig) = copy(
        serverUrl = config.serverUrl,
        fallbackUrl = config.fallbackUrl,
        profileName = config.name,
        apiKey = config.apiKey,
        plexToken = config.plexToken,
        serverType = config.serverType,
        activeProfileId = config.id,
        userName = config.userName.orEmpty(),
        password = "",
        isConfigLoaded = true,
        isConfigured = config.isValid,
        connectionStatus = if (config.isValid) ConnectionStatus.CONNECTED else ConnectionStatus.UNCONFIGURED
    )

    /** What was entered for the server that is being added, or null when signing in again. */
    private val newServer: NewServer?
        get() = _uiState.value.run { if (isAddingServer) NewServer(profileName, fallbackUrl) else null }

    private fun changeAccount(change: suspend () -> Unit) {
        viewModelScope.launch {
            beforeAccountChange()
            try {
                change()
            } catch (e: IOException) {
                _uiState.update { it.copy(errorMessage = e.message ?: "Couldn't save the change") }
            }
        }
    }

    private fun observeServerProfiles() {
        viewModelScope.launch {
            repository.serverProfiles.collect { profiles ->
                _uiState.update { it.copy(savedProfiles = profiles) }
            }
        }
    }

    fun updateServerUrl(url: String) {
        _uiState.update { it.copy(serverUrl = url, errorMessage = null) }
    }

    fun updateFallbackUrl(url: String) {
        _uiState.update { it.copy(fallbackUrl = url, errorMessage = null) }
    }

    fun updateProfileName(name: String) {
        _uiState.update { it.copy(profileName = name, errorMessage = null) }
    }

    fun updateApiKey(apiKey: String) {
        _uiState.update { it.copy(apiKey = apiKey, errorMessage = null) }
    }

    fun updateUserName(userName: String) {
        _uiState.update { it.copy(userName = userName, errorMessage = null) }
    }

    fun updatePassword(password: String) {
        _uiState.update { it.copy(password = password, errorMessage = null) }
    }

    fun updatePlexToken(token: String) {
        _uiState.update { it.copy(plexToken = token, errorMessage = null) }
    }

    fun startAddingServer() {
        _uiState.update {
            it.copy(
                isAddingServer = true,
                serverUrl = "",
                fallbackUrl = "",
                profileName = "",
                apiKey = "",
                userName = "",
                password = "",
                plexToken = null,
                errorMessage = null,
                testConnectionState = TestConnectionState.Idle
            )
        }
    }

    fun cancelAddingServer() {
        viewModelScope.launch {
            val config = repository.getServerConfigOnce()
            _uiState.update {
                it.copy(
                    isAddingServer = false,
                    serverUrl = config.serverUrl,
                    fallbackUrl = config.fallbackUrl,
                    profileName = config.name,
                    apiKey = config.apiKey,
                    plexToken = config.plexToken,
                    serverType = config.serverType,
                    userName = config.userName.orEmpty(),
                    password = "",
                    errorMessage = null
                )
            }
        }
    }

    fun switchProfile(profileId: String) {
        cancelPinJobs()
        _uiState.update { it.copy(isAddingServer = false, errorMessage = null, testConnectionState = TestConnectionState.Idle) }
        changeAccount {
            repository.switchProfile(profileId)
            observeAlertStatus()
        }
    }

    fun deleteProfile(profileId: String) {
        changeAccount {
            repository.deleteProfile(profileId)
        }
    }

    fun saveFallbackUrl() {
        val url = _uiState.value.fallbackUrl
        changeAccount {
            repository.saveFallbackUrl(url)
            _uiState.update { it.copy(saveSuccess = true) }
        }
    }

    fun startPlexAuth() {
        cancelPinJobs()
        _uiState.update {
            it.copy(
                plexAuthState = PlexAuthState.PlexPinLoading,
                errorMessage = null
            )
        }

        pinPollJob = viewModelScope.launch {
            repository.createPlexPin().fold(
                onSuccess = { pin ->
                    showPin(pin)
                    pollPlexPin(pin.id)
                },
                onFailure = { throwable ->
                    showPlexError(throwable.message ?: "Failed to create Plex PIN")
                }
            )
        }
    }

    /**
     * Waits for the user to enter the PIN at plex.tv/link, so they don't have to confirm it in the app.
     */
    private suspend fun pollPlexPin(pinId: Long) {
        repeat(PIN_POLL_ATTEMPTS) {
            delay(PIN_POLL_INTERVAL)
            checkPin(pinId)
            if (_uiState.value.plexAuthState !is PlexAuthState.PlexPinCreated) return
        }
        showPlexError("The Plex code expired. Try again to get a new one.")
    }

    /** Checks the PIN immediately, for example when the user returns from the browser. */
    fun checkPlexPinStatus(pinId: Long) {
        pinCheckJob?.cancel()
        pinCheckJob = viewModelScope.launch { checkPin(pinId) }
    }

    private suspend fun checkPin(pinId: Long) {
        // A failed check is usually a dropped connection; polling retries until the PIN expires
        val pin = repository.checkPlexPin(pinId).getOrNull() ?: return
        when (_uiState.value.plexAuthState) {
            // Another check already received the token
            is PlexAuthState.FindingServer,
            is PlexAuthState.ServerNeeded,
            is PlexAuthState.Authenticating,
            is PlexAuthState.Authenticated -> return
            else -> Unit
        }

        val authToken = pin.validAuthToken
        if (authToken != null) {
            authenticateWithPlexToken(authToken)
        } else {
            showPin(pin)
        }
    }

    private fun showPin(pin: PlexPinResponse) {
        _uiState.update {
            it.copy(
                plexAuthState = PlexAuthState.PlexPinCreated(
                    pinId = pin.id,
                    code = pin.code,
                    verificationUrl = pin.verificationUrl
                )
            )
        }
    }

    private fun showPlexError(message: String) {
        _uiState.update {
            it.copy(
                plexAuthState = PlexAuthState.Error(message),
                errorMessage = message
            )
        }
    }

    private fun cancelPinJobs() {
        pinPollJob?.cancel()
        pinCheckJob?.cancel()
    }

    fun authenticateWithPlexToken(authToken: String) {
        val currentUrl = _uiState.value.serverUrl
        if (currentUrl.isBlank()) {
            if (_uiState.value.isAddingServer) {
                // Looking for it would find the server that is already saved
                showServerNeeded(authToken, "Signed in to Plex. Enter the address of the new server below.")
            } else {
                findServerAndAuthenticate(authToken)
            }
            return
        }

        _uiState.update {
            it.copy(
                plexAuthState = PlexAuthState.Authenticating,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            beforeAccountChange()
            repository.authenticateWithPlex(currentUrl, authToken, newServer).fold(
                onSuccess = { user ->
                    val saved = repository.getServerConfigOnce()
                    _uiState.update {
                        it.showing(saved).copy(
                            isAddingServer = false,
                            plexAuthState = PlexAuthState.Authenticated(user, authToken),
                            isConfigured = true,
                            connectionStatus = ConnectionStatus.CONNECTED,
                            saveSuccess = true,
                            testConnectionState = TestConnectionState.Success(user),
                            errorMessage = null
                        )
                    }
                },
                onFailure = { throwable ->
                    showServerNeeded(authToken, throwable.message ?: "Could not reach the server")
                }
            )
        }
    }

    private fun findServerAndAuthenticate(authToken: String) {
        _uiState.update { it.copy(plexAuthState = PlexAuthState.FindingServer, errorMessage = null) }
        viewModelScope.launch {
            val serverUrl = repository.findServer(authToken)
            if (serverUrl != null) {
                _uiState.update { it.copy(serverUrl = serverUrl) }
                authenticateWithPlexToken(authToken)
            } else {
                showServerNeeded(
                    authToken,
                    "Signed in to Plex, but no Seerr or Ombi server was found next to your Plex server. Enter its address below."
                )
            }
        }
    }

    private fun showServerNeeded(authToken: String, message: String) {
        _uiState.update { it.copy(plexAuthState = PlexAuthState.ServerNeeded(authToken, message)) }
    }

    /** Finishes a Plex sign-in after the user has entered the server address. */
    fun continuePlexAuth() {
        val state = _uiState.value.plexAuthState as? PlexAuthState.ServerNeeded ?: return
        authenticateWithPlexToken(state.token)
    }

    fun resetPlexAuthState() {
        cancelPinJobs()
        _uiState.update { it.copy(plexAuthState = PlexAuthState.Idle) }
    }

    fun testConnection() {
        val currentUrl = _uiState.value.serverUrl
        val currentApiKey = _uiState.value.apiKey
        val currentPlexToken = _uiState.value.plexToken ?: ""

        if (currentUrl.isBlank() || (currentApiKey.isBlank() && currentPlexToken.isBlank())) {
            val errorMsg = "Server URL and API Key or Plex Token are required"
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
            val result = repository.testConnection(currentUrl, currentApiKey, currentPlexToken)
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
        val state = _uiState.value
        val currentUrl = state.serverUrl
        val currentApiKey = state.apiKey
        val currentPlexToken = state.plexToken ?: ""

        if (currentUrl.isBlank() || (currentApiKey.isBlank() && currentPlexToken.isBlank())) {
            _uiState.update { it.copy(errorMessage = "Server URL and API Key or Plex Token are required") }
            return
        }

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            // Verify before saving so a wrong URL or key is caught here, not on every later screen
            repository.testConnection(currentUrl, currentApiKey, currentPlexToken).onFailure { throwable ->
                val msg = throwable.message ?: "Failed to connect to server"
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        testConnectionState = TestConnectionState.Error(msg),
                        connectionStatus = ConnectionStatus.ERROR,
                        errorMessage = msg
                    )
                }
                return@launch
            }
            beforeAccountChange()
            try {
                repository.saveServerConfig(
                    serverUrl = currentUrl,
                    apiKey = currentApiKey,
                    plexToken = currentPlexToken.ifBlank { null },
                    fallbackUrl = state.fallbackUrl,
                    profileName = state.profileName,
                    asNewProfile = state.isAddingServer
                )
            } catch (e: IOException) {
                _uiState.update { it.copy(isSaving = false, errorMessage = e.message ?: "Couldn't save the server") }
                return@launch
            }
            val saved = repository.getServerConfigOnce()
            _uiState.update {
                it.showing(saved).copy(
                    isSaving = false,
                    isAddingServer = false,
                    saveSuccess = true,
                    isConfigured = true,
                    connectionStatus = ConnectionStatus.CONNECTED
                )
            }
            onSuccess?.invoke()
        }
    }

    /** Signs in with a username and password from Ombi. */
    fun signInWithPassword(onSuccess: (() -> Unit)? = null) {
        val state = _uiState.value
        if (!state.isValidAccountInput || state.isSaving) return

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }
        viewModelScope.launch {
            beforeAccountChange()
            repository.signInWithPassword(state.serverUrl, state.userName, state.password, newServer).fold(
                onSuccess = { user ->
                    val saved = repository.getServerConfigOnce()
                    _uiState.update {
                        it.showing(saved).copy(
                            isSaving = false,
                            isAddingServer = false,
                            password = "",
                            saveSuccess = true,
                            isConfigured = true,
                            connectionStatus = ConnectionStatus.CONNECTED,
                            testConnectionState = TestConnectionState.Success(user)
                        )
                    }
                    onSuccess?.invoke()
                },
                onFailure = { throwable ->
                    _uiState.update {
                        it.copy(isSaving = false, errorMessage = throwable.message ?: "Failed to connect to server")
                    }
                }
            )
        }
    }

    /** Checks whether Seerr sends instant alerts, since that can be changed on the server at any time. */
    fun observeAlertStatus() {
        alertStatusJob?.cancel()
        alertStatusJob = viewModelScope.launch {
            val settings = repository.getServerSettings().getOrNull()
            // A saved address says nothing about whether the server answers right now
            _uiState.update {
                it.copy(connectionStatus = if (settings != null) ConnectionStatus.CONNECTED else ConnectionStatus.ERROR)
            }
            repository.isPushRegistered.collect { isRegistered ->
                _uiState.update {
                    it.copy(
                        alertStatus = when {
                            settings == null -> null
                            it.serverType == ServerType.OMBI -> AlertStatus.NOT_SUPPORTED
                            !settings.webPushEnabled -> AlertStatus.OFF_ON_SERVER
                            isRegistered -> AlertStatus.INSTANT
                            else -> AlertStatus.NOT_REGISTERED
                        }
                    )
                }
            }
        }
    }

    fun clearServerConfig() {
        cancelPinJobs()
        changeAccount {
            repository.clearServerConfig()
            _uiState.update {
                it.copy(
                    isAddingServer = false,
                    password = "",
                    testConnectionState = TestConnectionState.Idle,
                    plexAuthState = PlexAuthState.Idle
                )
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    /** Keeps a message from showing again the next time the screen opens. */
    fun messageShown() {
        _uiState.update { it.copy(saveSuccess = false, errorMessage = null) }
    }

    private companion object {
        val PIN_POLL_INTERVAL = 3.seconds
        const val PIN_POLL_ATTEMPTS = 300 // Plex PINs expire after 15 minutes
    }
}

class ServerConfigViewModelFactory(
    private val repository: SeerrRepository,
    private val beforeAccountChange: suspend () -> Unit = {}
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ServerConfigViewModel::class.java)) {
            return ServerConfigViewModel(repository, beforeAccountChange) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
