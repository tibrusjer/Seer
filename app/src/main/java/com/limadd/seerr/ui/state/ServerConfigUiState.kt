package com.limadd.seerr.ui.state

/** How this device hears about requests. */
enum class AlertStatus {
    INSTANT,
    /** Seerr would send push messages, but this device isn't registered for them. */
    NOT_REGISTERED,
    /** Web Push is turned off in Seerr. */
    OFF_ON_SERVER
}

/**
 * UI State for the Server Configuration screen.
 */
data class ServerConfigUiState(
    val serverUrl: String = "",
    val apiKey: String = "",
    val plexToken: String? = null,
    val isConfigLoaded: Boolean = false,
    val isConfigured: Boolean = false,
    val connectionStatus: ConnectionStatus = ConnectionStatus.UNCONFIGURED,
    val testConnectionState: TestConnectionState = TestConnectionState.Idle,
    val plexAuthState: PlexAuthState = PlexAuthState.Idle,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val errorMessage: String? = null,
    /** Null while unknown. */
    val alertStatus: AlertStatus? = null
) {
    /**
     * Checks if server URL and either API key or Plex token are validly provided.
     */
    val isValidInput: Boolean
        get() = serverUrl.isNotBlank() && (apiKey.isNotBlank() || !plexToken.isNullOrBlank())
}
