package com.limadd.seerr

import com.limadd.seerr.data.local.NewServer
import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.PlexPinResponse
import com.limadd.seerr.data.model.User
import com.limadd.seerr.data.model.PublicSettings
import com.limadd.seerr.data.model.ServerType
import com.limadd.seerr.ui.state.AlertStatus
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.PlexAuthState
import com.limadd.seerr.ui.state.TestConnectionState
import com.limadd.seerr.ui.viewmodel.ServerConfigViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ServerConfigViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeSeerrRepository
    private lateinit var viewModel: ServerConfigViewModel

    @Before
    fun setUp() {
        repository = FakeSeerrRepository()
        viewModel = ServerConfigViewModel(repository)
    }

    @Test
    fun `observes initial empty server config from repository`() = runTest {
        val state = viewModel.uiState.value
        assertEquals("", state.serverUrl)
        assertEquals("", state.apiKey)
        assertFalse(state.isConfigured)
        assertEquals(ConnectionStatus.UNCONFIGURED, state.connectionStatus)
    }

    @Test
    fun `observes updated server config from repository`() = runTest {
        repository.serverConfigFlow.value = ServerConfig(
            serverUrl = "http://seerr.local:5055",
            apiKey = "test_key_123"
        )

        val state = viewModel.uiState.value
        assertEquals("http://seerr.local:5055", state.serverUrl)
        assertEquals("test_key_123", state.apiKey)
        assertTrue(state.isConfigured)
        assertEquals(ConnectionStatus.CONNECTED, state.connectionStatus)
    }

    @Test
    fun `updateServerUrl updates field and clears error`() = runTest {
        viewModel.updateServerUrl("http://new-url.com")
        val state = viewModel.uiState.value
        assertEquals("http://new-url.com", state.serverUrl)
        assertNull(state.errorMessage)
    }

    @Test
    fun `updateApiKey updates field and clears error`() = runTest {
        viewModel.updateApiKey("new_api_key")
        val state = viewModel.uiState.value
        assertEquals("new_api_key", state.apiKey)
        assertNull(state.errorMessage)
    }

    @Test
    fun `updatePlexToken updates field and clears error`() = runTest {
        viewModel.updatePlexToken("plex_token_xyz")
        val state = viewModel.uiState.value
        assertEquals("plex_token_xyz", state.plexToken)
        assertNull(state.errorMessage)
    }

    @Test
    fun `testConnection with blank input updates error state`() = runTest {
        viewModel.updateServerUrl("")
        viewModel.updateApiKey("")
        viewModel.updatePlexToken("")
        viewModel.testConnection()

        val state = viewModel.uiState.value
        assertTrue(state.testConnectionState is TestConnectionState.Error)
        assertEquals("Server URL and API Key or Plex Token are required", state.errorMessage)
    }

    @Test
    fun `testConnection with valid config updates state to Success`() = runTest {
        viewModel.updateServerUrl("http://seerr.example.com")
        viewModel.updateApiKey("valid_key")
        repository.testConnectionResult = Result.success(User(id = 1, username = "AdminUser"))

        viewModel.testConnection()

        val state = viewModel.uiState.value
        assertTrue(state.testConnectionState is TestConnectionState.Success)
        val user = (state.testConnectionState as TestConnectionState.Success).user
        assertEquals("AdminUser", user.username)
        assertEquals(ConnectionStatus.CONNECTED, state.connectionStatus)
        assertNull(state.errorMessage)
    }

    @Test
    fun `testConnection with invalid server returns Error`() = runTest {
        viewModel.updateServerUrl("http://invalid.url")
        viewModel.updateApiKey("wrong_key")
        repository.testConnectionResult = Result.failure(Exception("HTTP 401 Unauthorized"))

        viewModel.testConnection()

        val state = viewModel.uiState.value
        assertTrue(state.testConnectionState is TestConnectionState.Error)
        assertEquals(ConnectionStatus.ERROR, state.connectionStatus)
        assertEquals("HTTP 401 Unauthorized", state.errorMessage)
    }

    @Test
    fun `startPlexAuth creates PIN and updates state to PlexPinCreated`() = runTest {
        repository.createPlexPinResult = Result.success(
            PlexPinResponse(id = 999, code = "WXYZ", clientIdentifier = "test-client")
        )

        viewModel.startPlexAuth()

        val state = viewModel.uiState.value
        assertTrue(state.plexAuthState is PlexAuthState.PlexPinCreated)
        val pinState = state.plexAuthState as PlexAuthState.PlexPinCreated
        assertEquals(999L, pinState.pinId)
        assertEquals("WXYZ", pinState.code)
    }

    @Test
    fun `startPlexAuth signs in automatically once the code is entered`() = runTest {
        viewModel.updateServerUrl("http://seerr.local:5055")
        repository.checkPlexPinResult = Result.success(PlexPinResponse(id = 12345, code = "ABCD"))
        viewModel.startPlexAuth()

        advanceTimeBy(10.seconds)
        assertTrue(viewModel.uiState.value.plexAuthState is PlexAuthState.PlexPinCreated)

        // A dropped connection must not end the sign-in
        repository.checkPlexPinResult = Result.failure(Exception("offline"))
        advanceTimeBy(10.seconds)
        assertTrue(viewModel.uiState.value.plexAuthState is PlexAuthState.PlexPinCreated)

        repository.checkPlexPinResult = Result.success(PlexPinResponse(id = 12345, code = "ABCD", authToken = "token"))
        advanceTimeBy(4.seconds)
        assertTrue(viewModel.uiState.value.plexAuthState is PlexAuthState.Authenticated)
        assertEquals("token", repository.savedPlexToken)
    }

    @Test
    fun `startPlexAuth reports an expired code`() = runTest {
        repository.checkPlexPinResult = Result.success(PlexPinResponse(id = 12345, code = "ABCD"))
        viewModel.startPlexAuth()

        advanceTimeBy(901.seconds)

        assertTrue(viewModel.uiState.value.plexAuthState is PlexAuthState.Error)
    }

    @Test
    fun `resetPlexAuthState stops waiting for the code`() = runTest {
        viewModel.updateServerUrl("http://seerr.local:5055")
        viewModel.startPlexAuth()
        viewModel.resetPlexAuthState()

        advanceTimeBy(10.seconds)

        assertEquals(PlexAuthState.Idle, viewModel.uiState.value.plexAuthState)
        assertNull(repository.savedPlexToken)
    }

    @Test
    fun `saveServerConfig does not save when the server rejects the credentials`() = runTest {
        viewModel.updateServerUrl("http://seerr.local:5055")
        viewModel.updateApiKey("wrong")
        repository.testConnectionResult = Result.failure(Exception("denied"))

        viewModel.saveServerConfig()

        assertNull(repository.savedApiKey)
        assertFalse(viewModel.uiState.value.isConfigured)
        assertEquals("denied", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `startPlexAuth failure updates state to Error`() = runTest {
        repository.createPlexPinResult = Result.failure(Exception("Network Timeout"))

        viewModel.startPlexAuth()

        val state = viewModel.uiState.value
        assertTrue(state.plexAuthState is PlexAuthState.Error)
        val errorState = state.plexAuthState as PlexAuthState.Error
        assertEquals("Network Timeout", errorState.message)
    }

    @Test
    fun `checkPlexPinStatus when PIN authorized triggers authenticateWithPlexToken and transitions to Authenticated`() = runTest {
        viewModel.updateServerUrl("http://seerr.local:5055")
        repository.checkPlexPinResult = Result.success(
            PlexPinResponse(id = 999, code = "WXYZ", authToken = "valid_auth_token_123")
        )
        repository.authenticateWithPlexResult = Result.success(User(id = 42, username = "PlexAdmin"))

        viewModel.checkPlexPinStatus(999L)

        val state = viewModel.uiState.value
        assertTrue(state.plexAuthState is PlexAuthState.Authenticated)
        val authState = state.plexAuthState as PlexAuthState.Authenticated
        assertEquals("PlexAdmin", authState.user.username)
        assertEquals("valid_auth_token_123", authState.token)
        assertEquals("valid_auth_token_123", repository.savedPlexToken)
        assertTrue(state.isConfigured)
        assertEquals(ConnectionStatus.CONNECTED, state.connectionStatus)
    }

    @Test
    fun `checkPlexPinStatus when PIN not authorized retains PlexPinCreated state`() = runTest {
        repository.checkPlexPinResult = Result.success(
            PlexPinResponse(id = 999, code = "WXYZ", authToken = null)
        )

        viewModel.checkPlexPinStatus(999L)

        val state = viewModel.uiState.value
        assertTrue(state.plexAuthState is PlexAuthState.PlexPinCreated)
        val pinState = state.plexAuthState as PlexAuthState.PlexPinCreated
        assertEquals(999L, pinState.pinId)
        assertEquals("WXYZ", pinState.code)
    }

    @Test
    fun `Plex sign-in finds the server when no URL was entered`() = runTest {
        repository.foundServer = "http://192.168.1.10:5055"

        viewModel.authenticateWithPlexToken("some_token")

        assertTrue(viewModel.uiState.value.plexAuthState is PlexAuthState.Authenticated)
        assertEquals("http://192.168.1.10:5055", repository.savedServerUrl)
        assertEquals("some_token", repository.savedPlexToken)
    }

    @Test
    fun `Plex sign-in asks for the address without a new code when no server is found`() = runTest {
        viewModel.authenticateWithPlexToken("some_token")
        assertTrue(viewModel.uiState.value.plexAuthState is PlexAuthState.ServerNeeded)

        // A wrong address must not lose the Plex sign-in either
        repository.authenticateWithPlexResult = Result.failure(Exception("unreachable"))
        viewModel.updateServerUrl("http://wrong:5055")
        viewModel.continuePlexAuth()
        assertEquals(
            PlexAuthState.ServerNeeded("some_token", "unreachable"),
            viewModel.uiState.value.plexAuthState
        )

        repository.authenticateWithPlexResult = Result.success(User(id = 1, username = "PlexUser"))
        viewModel.updateServerUrl("http://seerr.local:5055")
        viewModel.continuePlexAuth()
        assertTrue(viewModel.uiState.value.plexAuthState is PlexAuthState.Authenticated)
        assertEquals("http://seerr.local:5055", repository.savedServerUrl)
    }

    @Test
    fun `resetPlexAuthState resets plexAuthState to Idle`() = runTest {
        viewModel.startPlexAuth()
        viewModel.resetPlexAuthState()

        val state = viewModel.uiState.value
        assertEquals(PlexAuthState.Idle, state.plexAuthState)
    }

    @Test
    fun `saveServerConfig saves to repository and updates UI state`() = runTest {
        viewModel.updateServerUrl("http://myseerr.org:5055")
        viewModel.updateApiKey("my_secret_key")

        var callbackCalled = false
        viewModel.saveServerConfig { callbackCalled = true }

        val state = viewModel.uiState.value
        assertEquals("http://myseerr.org:5055", repository.savedServerUrl)
        assertEquals("my_secret_key", repository.savedApiKey)
        assertTrue(state.saveSuccess)
        assertTrue(state.isConfigured)
        assertEquals(ConnectionStatus.CONNECTED, state.connectionStatus)
        assertTrue(callbackCalled)
    }

    @Test
    fun `alert status follows the server setting and the registration`() = runTest {
        viewModel.observeAlertStatus()
        assertEquals(AlertStatus.OFF_ON_SERVER, viewModel.uiState.value.alertStatus)

        repository.serverSettingsResult = Result.success(PublicSettings(webPushEnabled = true))
        viewModel.observeAlertStatus()
        assertEquals(AlertStatus.NOT_REGISTERED, viewModel.uiState.value.alertStatus)

        repository.isPushRegistered.value = true
        assertEquals(AlertStatus.INSTANT, viewModel.uiState.value.alertStatus)
    }

    @Test
    fun `signs in with an Ombi account and forgets the password`() = runTest {
        viewModel.updateServerUrl("http://ombi.local:3579")
        viewModel.updateUserName("bob")
        viewModel.updatePassword("wrong")
        repository.signInWithPasswordResult = Result.failure(Exception("Wrong username or password."))
        viewModel.signInWithPassword()
        assertEquals("Wrong username or password.", viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.isConfigured)

        repository.signInWithPasswordResult = Result.success(User(id = 5, username = "bob"))
        viewModel.updatePassword("right")
        viewModel.signInWithPassword()

        val state = viewModel.uiState.value
        assertTrue(state.isConfigured)
        assertEquals(ServerType.OMBI, state.serverType)
        assertEquals("", state.password)

        viewModel.observeAlertStatus()
        assertEquals(AlertStatus.NOT_SUPPORTED, viewModel.uiState.value.alertStatus)
    }

    @Test
    fun `clearServerConfig clears repository and resets state`() = runTest {
        repository.serverConfigFlow.value = ServerConfig(
            serverUrl = "http://seerr.local:5055",
            apiKey = "key123"
        )
        viewModel.clearServerConfig()

        assertTrue(repository.clearConfigCalled)
        val state = viewModel.uiState.value
        assertEquals("", state.serverUrl)
        assertEquals("", state.apiKey)
        assertFalse(state.isConfigured)
        assertEquals(ConnectionStatus.UNCONFIGURED, state.connectionStatus)
        assertEquals(PlexAuthState.Idle, state.plexAuthState)
    }

    @Test
    fun `clearError clears error message`() = runTest {
        viewModel.testConnection() // generates blank error
        viewModel.clearError()

        assertNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `adding a server with Plex keeps the saved one and asks for the address`() = runTest {
        repository.saveServerConfig("http://first:5055", "key")
        repository.foundServer = "http://first:5055"
        viewModel.startAddingServer()
        viewModel.updateProfileName("Cabin")

        viewModel.authenticateWithPlexToken("token")
        assertTrue(viewModel.uiState.value.plexAuthState is PlexAuthState.ServerNeeded)

        viewModel.updateServerUrl("http://second:5055")
        viewModel.continuePlexAuth()

        assertEquals(NewServer(name = "Cabin"), repository.addedServer)
        assertEquals(2, repository.serverProfilesFlow.value.size)
        assertEquals("http://second:5055", viewModel.uiState.value.serverUrl)
        assertFalse(viewModel.uiState.value.isAddingServer)
    }

    @Test
    fun `finishes decisions for the current server before switching`() = runTest {
        repository.saveServerConfig("http://first:5055", "key")
        val first = repository.serverConfigFlow.value.id
        repository.saveServerConfig("http://second:5055", "key", asNewProfile = true)
        var serverDuringFinish = ""
        viewModel = ServerConfigViewModel(repository) { serverDuringFinish = repository.getServerConfigOnce().serverUrl }

        viewModel.switchProfile(first)

        assertEquals("http://second:5055", serverDuringFinish)
        assertEquals("http://first:5055", viewModel.uiState.value.serverUrl)
    }

    @Test
    fun `shows an error when a change can't be stored`() = runTest {
        repository.switchProfileError = IOException("Couldn't store")
        viewModel.switchProfile("any")
        assertEquals("Couldn't store", viewModel.uiState.value.errorMessage)
    }
}
