package com.limadd.seerr

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.User
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.TestConnectionState
import com.limadd.seerr.ui.viewmodel.ServerConfigViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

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
    fun `testConnection with blank input updates error state`() = runTest {
        viewModel.updateServerUrl("")
        viewModel.updateApiKey("")
        viewModel.testConnection()

        val state = viewModel.uiState.value
        assertTrue(state.testConnectionState is TestConnectionState.Error)
        assertEquals("Server URL and API Key are required", state.errorMessage)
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
    fun `saveFcmToken delegates to repository`() = runTest {
        viewModel.saveFcmToken("sample_fcm_token_xyz")

        val state = viewModel.uiState.value
        assertEquals("sample_fcm_token_xyz", repository.savedFcmToken)
        assertEquals("sample_fcm_token_xyz", state.fcmToken)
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
    }

    @Test
    fun `clearError clears error message`() = runTest {
        viewModel.testConnection() // generates blank error
        viewModel.clearError()

        assertNull(viewModel.uiState.value.errorMessage)
    }
}
