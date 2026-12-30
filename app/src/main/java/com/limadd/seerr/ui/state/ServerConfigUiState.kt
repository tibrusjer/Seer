package com.limadd.seerr.ui.state

/**
 * UI State for the Server Configuration screen.
 */
data class ServerConfigUiState(
    val serverUrl: String = "",
    val apiKey: String = "",
    val fcmToken: String? = null,
    val isConfigured: Boolean = false,
    val connectionStatus: ConnectionStatus = ConnectionStatus.UNCONFIGURED,
    val testConnectionState: TestConnectionState = TestConnectionState.Idle,
    val isSaving: Boolean = false,
    val saveSuccess: Boolean = false,
    val errorMessage: String? = null
) {
    /**
     * Checks if current input is non-blank.
     */
    val isValidInput: Boolean
        get() = serverUrl.isNotBlank() && apiKey.isNotBlank()
}
