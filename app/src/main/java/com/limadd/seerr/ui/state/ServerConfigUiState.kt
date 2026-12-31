package com.limadd.seerr.ui.state

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.ServerType

/** How this device hears about requests. */
enum class AlertStatus {
    INSTANT,
    /** Seerr would send push messages, but this device isn't registered for them. */
    NOT_REGISTERED,
    /** Web Push is turned off in Seerr. */
    OFF_ON_SERVER,
    /** The server can't send push messages to apps, as is the case for Ombi. */
    NOT_SUPPORTED
}

/**
 * UI State for the Server Configuration screen.
 */
data class ServerConfigUiState(
    val serverUrl: String = "",
    val fallbackUrl: String = "",
    val profileName: String = "",
    val apiKey: String = "",
    val plexToken: String? = null,
    /** Which kind of server is connected. Found out while signing in. */
    val serverType: ServerType = ServerType.SEERR,
    val activeProfileId: String = ServerConfig.DEFAULT_PROFILE_ID,
    val savedProfiles: List<ServerConfig> = emptyList(),
    val isAddingServer: Boolean = false,
    val userName: String = "",
    val password: String = "",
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
    /** Checks if server URL and either API key or Plex token are validly provided. */
    val isValidInput: Boolean
        get() = serverUrl.isNotBlank() && (apiKey.isNotBlank() || !plexToken.isNullOrBlank())

    val isValidAccountInput: Boolean
        get() = serverUrl.isNotBlank() && userName.isNotBlank() && password.isNotEmpty()
}
