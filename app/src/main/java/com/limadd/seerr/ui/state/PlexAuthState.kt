package com.limadd.seerr.ui.state

import com.limadd.seerr.data.model.User

/**
 * State flow transitions for Plex OAuth authentication flow.
 */
sealed interface PlexAuthState {
    data object Idle : PlexAuthState
    data object PlexPinLoading : PlexAuthState
    data class PlexPinCreated(
        val pinId: Long,
        val code: String,
        val verificationUrl: String
    ) : PlexAuthState
    data object FindingServer : PlexAuthState

    /** Plex sign-in worked, but the Seerr address is missing or wrong. Keeps the token so no new code is needed. */
    data class ServerNeeded(val token: String, val message: String) : PlexAuthState
    data object Authenticating : PlexAuthState
    data class Authenticated(val user: User, val token: String) : PlexAuthState
    data class Error(val message: String) : PlexAuthState
}
