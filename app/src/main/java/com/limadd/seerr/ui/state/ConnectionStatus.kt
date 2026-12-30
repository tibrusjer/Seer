package com.limadd.seerr.ui.state

/**
 * Represents the connection status between Seerr app and the Seerr server.
 */
enum class ConnectionStatus {
    UNCONFIGURED,
    TESTING,
    CONNECTED,
    DISCONNECTED,
    ERROR
}
