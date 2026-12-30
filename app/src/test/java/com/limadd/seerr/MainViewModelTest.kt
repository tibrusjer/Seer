package com.limadd.seerr

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.RequestItemActionState
import com.limadd.seerr.ui.viewmodel.MainViewModel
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
class MainViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeSeerrRepository
    private lateinit var viewModel: MainViewModel

    private val sampleRequests = listOf(
        MediaRequest(id = 101, status = 1, media = MediaInfo(title = "Oppenheimer")),
        MediaRequest(id = 102, status = 1, media = MediaInfo(name = "The Last of Us")),
        MediaRequest(id = 103, status = 1, media = MediaInfo(title = "Spider-Man: Across the Spider-Verse"))
    )

    @Before
    fun setUp() {
        repository = FakeSeerrRepository()
        repository.getPendingRequestsResult = Result.success(sampleRequests)
        repository.getRequestCountResult = Result.success(RequestCountResponse(pending = 3))
    }

    @Test
    fun `initial state is unconfigured when server config is empty`() = runTest {
        viewModel = MainViewModel(repository)
        val state = viewModel.uiState.value

        assertEquals(ConnectionStatus.UNCONFIGURED, state.connectionStatus)
        assertTrue(state.requests.isEmpty())
    }

    @Test
    fun `automatically loads pending requests when server config is valid`() = runTest {
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)

        val state = viewModel.uiState.value
        assertEquals(ConnectionStatus.CONNECTED, state.connectionStatus)
        assertEquals(3, state.requests.size)
        assertEquals(3, state.pendingCount)
        assertEquals("Oppenheimer", state.requests[0].title)
    }

    @Test
    fun `loadPendingRequests sets error state when repository fails`() = runTest {
        repository.getPendingRequestsResult = Result.failure(Exception("Network Timeout"))
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)

        val state = viewModel.uiState.value
        assertEquals(ConnectionStatus.ERROR, state.connectionStatus)
        assertEquals("Network Timeout", state.error)
        assertFalse(state.isLoading)
    }

    @Test
    fun `refreshPendingRequests updates request list and sets isRefreshing false`() = runTest {
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)

        val updatedRequests = listOf(
            MediaRequest(id = 104, status = 1, media = MediaInfo(title = "Dune: Part Two"))
        )
        repository.getPendingRequestsResult = Result.success(updatedRequests)
        repository.getRequestCountResult = Result.success(RequestCountResponse(pending = 1))

        viewModel.refreshPendingRequests()

        val state = viewModel.uiState.value
        assertFalse(state.isRefreshing)
        assertEquals(1, state.requests.size)
        assertEquals("Dune: Part Two", state.requests[0].title)
        assertEquals(1, state.pendingCount)
    }

    @Test
    fun `approveRequest updates action state, item status to APPROVED, and decrements pending count`() = runTest {
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)

        repository.approveRequestResult = Result.success(MediaRequest(id = 101, status = 2))

        viewModel.approveRequest(101)

        val state = viewModel.uiState.value
        assertEquals(RequestItemActionState.APPROVED, state.actionStates[101])
        val approvedItem = state.requests.find { it.id == 101 }
        assertEquals(RequestStatus.APPROVED, approvedItem?.statusEnum)
        assertEquals(2, state.pendingCount)
        assertEquals(listOf(101), repository.approveCalls)
    }

    @Test
    fun `approveRequest handles failure and sets error message`() = runTest {
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)

        repository.approveRequestResult = Result.failure(Exception("HTTP 500 Internal Error"))

        viewModel.approveRequest(101)

        val state = viewModel.uiState.value
        assertEquals(RequestItemActionState.ERROR, state.actionStates[101])
        assertEquals("HTTP 500 Internal Error", state.error)
    }

    @Test
    fun `declineRequest updates action state, item status to DECLINED, and decrements pending count`() = runTest {
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)

        repository.declineRequestResult = Result.success(MediaRequest(id = 102, status = 3))

        viewModel.declineRequest(102)

        val state = viewModel.uiState.value
        assertEquals(RequestItemActionState.DECLINED, state.actionStates[102])
        val declinedItem = state.requests.find { it.id == 102 }
        assertEquals(RequestStatus.DECLINED, declinedItem?.statusEnum)
        assertEquals(2, state.pendingCount)
        assertEquals(listOf(102), repository.declineCalls)
    }

    @Test
    fun `declineRequest handles failure and sets error message`() = runTest {
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)

        repository.declineRequestResult = Result.failure(Exception("Permission denied"))

        viewModel.declineRequest(102)

        val state = viewModel.uiState.value
        assertEquals(RequestItemActionState.ERROR, state.actionStates[102])
        assertEquals("Permission denied", state.error)
    }

    @Test
    fun `handleDeepLinkRequestId sets highlightedRequestId and fetches missing item`() = runTest {
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)

        val deepLinkRequest = MediaRequest(id = 999, status = 1, media = MediaInfo(title = "Deep Link Movie"))
        repository.getRequestByIdResult = Result.success(deepLinkRequest)

        viewModel.handleDeepLinkRequestId(999)

        val state = viewModel.uiState.value
        assertEquals(999, state.highlightedRequestId)
        assertTrue(state.requests.any { it.id == 999 })
        assertEquals("Deep Link Movie", state.requests[0].title)
    }

    @Test
    fun `checkConnection updates connection status when test succeeds`() = runTest {
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)

        viewModel.checkConnection()

        val state = viewModel.uiState.value
        assertEquals(ConnectionStatus.CONNECTED, state.connectionStatus)
    }

    @Test
    fun `clearError resets error message in state`() = runTest {
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)
        repository.approveRequestResult = Result.failure(Exception("Error occurred"))

        viewModel.approveRequest(101)
        assertEquals("Error occurred", viewModel.uiState.value.error)

        viewModel.clearError()
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `clearHighlightedRequestId resets highlightedRequestId`() = runTest {
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)

        viewModel.handleDeepLinkRequestId(101)
        assertEquals(101, viewModel.uiState.value.highlightedRequestId)

        viewModel.clearHighlightedRequestId()
        assertNull(viewModel.uiState.value.highlightedRequestId)
    }
}
