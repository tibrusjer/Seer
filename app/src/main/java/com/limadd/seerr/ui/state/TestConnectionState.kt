package com.limadd.seerr.ui.state

import com.limadd.seerr.data.model.User

/**
 * Represents the state of testing connection to a Seerr server URL with an API key.
 */
sealed interface TestConnectionState {
    data object Idle : TestConnectionState
    data object Testing : TestConnectionState
    data class Success(val user: User) : TestConnectionState
    data class Error(val message: String) : TestConnectionState
}
