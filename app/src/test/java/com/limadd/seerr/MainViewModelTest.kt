package com.limadd.seerr

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestCountResponse
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.data.model.User
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.RequestFilter
import com.limadd.seerr.ui.viewmodel.MainViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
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
        repository.getAllRequestsResult = Result.success(sampleRequests)
        repository.getRequestCountResult = Result.success(RequestCountResponse(pending = 3))
    }

    private fun connect() {
        repository.serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "valid_api_key")
        viewModel = MainViewModel(repository)
    }

    private fun connectAsRegularUser() {
        repository.currentUserResult = Result.success(User(id = 7, username = "Guest", permissions = 32))
        connect()
    }

    /** Lets the time to undo run out. */
    private fun TestScope.waitForDecision() {
        advanceTimeBy(6_000)
        runCurrent()
    }

    @Test
    fun `initial state is unconfigured when server config is empty`() = runTest {
        viewModel = MainViewModel(repository)
        val state = viewModel.uiState.value

        assertEquals(ConnectionStatus.UNCONFIGURED, state.connectionStatus)
        assertTrue(state.requests.isEmpty())
    }

    @Test
    fun `someone who can approve starts with everyone's pending requests`() = runTest {
        connect()

        val state = viewModel.uiState.value
        assertEquals(ConnectionStatus.CONNECTED, state.connectionStatus)
        assertEquals(3, state.requests.size)
        assertEquals(3, state.pendingCount)
        assertEquals("Oppenheimer", state.requests[0].title)
        assertEquals(RequestFilter.PENDING, state.filter)
        assertEquals("pending" to null, repository.requestQueries.last())
    }

    @Test
    fun `everyone else sees all of their own requests and no badge`() = runTest {
        connectAsRegularUser()

        val state = viewModel.uiState.value
        assertFalse(state.canManageRequests)
        assertEquals(RequestFilter.ALL, state.filter)
        assertEquals(0, state.visiblePendingCount)
        assertEquals("all" to 7, repository.requestQueries.last())
    }

    @Test
    fun `someone who can't approve can't decide`() = runTest {
        connectAsRegularUser()

        viewModel.approveRequest(101)
        waitForDecision()

        assertNull(viewModel.uiState.value.heldDecision)
        assertTrue(repository.approveCalls.isEmpty())
    }

    @Test
    fun `loading sets error state when repository fails`() = runTest {
        repository.getAllRequestsResult = Result.failure(Exception("Network Timeout"))
        connect()

        val state = viewModel.uiState.value
        assertEquals(ConnectionStatus.ERROR, state.connectionStatus)
        assertEquals("Network Timeout", state.error)
        assertFalse(state.isLoading)
    }

    @Test
    fun `refreshRequests updates request list and sets isRefreshing false`() = runTest {
        connect()

        repository.getAllRequestsResult = Result.success(
            listOf(MediaRequest(id = 104, status = 1, media = MediaInfo(title = "Dune: Part Two")))
        )
        repository.getRequestCountResult = Result.success(RequestCountResponse(pending = 1))
        viewModel.refreshRequests()

        val state = viewModel.uiState.value
        assertFalse(state.isRefreshing)
        assertEquals(1, state.requests.size)
        assertEquals("Dune: Part Two", state.requests[0].title)
        assertEquals(1, state.pendingCount)
    }

    @Test
    fun `selecting a filter loads that list`() = runTest {
        connect()

        viewModel.selectFilter(RequestFilter.AVAILABLE)

        assertEquals(RequestFilter.AVAILABLE, viewModel.uiState.value.filter)
        assertEquals("available" to null, repository.requestQueries.last())
    }

    @Test
    fun `list reloads when requests change elsewhere`() = runTest {
        connect()
        repository.getAllRequestsResult = Result.success(sampleRequests.take(1))

        repository.requestChanges.emit(Unit)

        assertEquals(listOf(101), viewModel.uiState.value.requests.map { it.id })
    }

    @Test
    fun `approving hides the request at once but tells the server later`() = runTest(mainDispatcherRule.testDispatcher) {
        connect()

        viewModel.approveRequest(101)

        assertEquals(listOf(102, 103), viewModel.uiState.value.visibleRequests.map { it.id })
        assertEquals(2, viewModel.uiState.value.visiblePendingCount)
        assertTrue(repository.approveCalls.isEmpty())

        waitForDecision()

        assertEquals(listOf(101), repository.approveCalls)
        assertNull(viewModel.uiState.value.heldDecision)
        assertEquals(listOf(102, 103), viewModel.uiState.value.requests.map { it.id })
        assertEquals(2, viewModel.uiState.value.visiblePendingCount)
    }

    @Test
    fun `undo brings the request back and never tells the server`() = runTest(mainDispatcherRule.testDispatcher) {
        connect()

        viewModel.declineRequest(102)
        viewModel.undoDecision()
        waitForDecision()

        assertTrue(repository.declineCalls.isEmpty())
        assertEquals(listOf(101, 102, 103), viewModel.uiState.value.visibleRequests.map { it.id })
        assertEquals(3, viewModel.uiState.value.visiblePendingCount)
    }

    @Test
    fun `a second decision sends the first one right away`() = runTest(mainDispatcherRule.testDispatcher) {
        connect()

        viewModel.approveRequest(101)
        viewModel.declineRequest(102)

        assertEquals(listOf(101), repository.approveCalls)
        assertTrue(repository.declineCalls.isEmpty())

        waitForDecision()

        assertEquals(listOf(101), repository.approveCalls)
        assertEquals(listOf(102), repository.declineCalls)
    }

    @Test
    fun `leaving the app sends the held decision once`() = runTest(mainDispatcherRule.testDispatcher) {
        connect()

        viewModel.approveRequest(101)
        viewModel.sendHeldDecision()
        waitForDecision()

        assertEquals(listOf(101), repository.approveCalls)
    }

    @Test
    fun `other filters keep the request and show the new status`() = runTest(mainDispatcherRule.testDispatcher) {
        connect()
        viewModel.selectFilter(RequestFilter.ALL)

        viewModel.declineRequest(102)
        viewModel.sendHeldDecision()

        assertEquals(RequestStatus.DECLINED, viewModel.uiState.value.requests.find { it.id == 102 }?.statusEnum)
    }

    @Test
    fun `a failed decision brings the request back with the server's reason`() =
        runTest(mainDispatcherRule.testDispatcher) {
            connect()
            repository.approveRequestResult = Result.failure(Exception("Permission denied"))

            viewModel.approveRequest(101)
            waitForDecision()

            val state = viewModel.uiState.value
            assertEquals("Oppenheimer: Permission denied", state.error)
            assertTrue(state.visibleRequests.any { it.id == 101 })
            assertEquals(3, state.visiblePendingCount)

            viewModel.clearError()
            assertNull(viewModel.uiState.value.error)
        }

    @Test
    fun `handleDeepLinkRequestId sets highlightedRequestId and fetches missing item`() = runTest {
        connect()
        repository.getRequestByIdResult = Result.success(
            MediaRequest(id = 999, status = 1, media = MediaInfo(title = "Deep Link Movie"))
        )

        viewModel.handleDeepLinkRequestId(999)

        val state = viewModel.uiState.value
        assertEquals(999, state.highlightedRequestId)
        assertEquals("Deep Link Movie", state.requests[0].title)

        // It isn't part of the loaded list, but the user came for it
        viewModel.refreshRequests()
        assertEquals(999, viewModel.uiState.value.requests[0].id)
    }

    @Test
    fun `clearHighlightedRequestId resets highlightedRequestId`() = runTest {
        connect()

        viewModel.handleDeepLinkRequestId(101)
        assertEquals(101, viewModel.uiState.value.highlightedRequestId)

        viewModel.clearHighlightedRequestId()
        assertNull(viewModel.uiState.value.highlightedRequestId)
    }

    @Test
    fun `cancelRequest allows owner on pending request with undo and blocks unauthorized user`() =
        runTest(mainDispatcherRule.testDispatcher) {
            repository.getAllRequestsResult = Result.success(
                listOf(
                    MediaRequest(id = 201, status = 1, requestedBy = User(id = 7, username = "Guest"), media = MediaInfo(title = "Mine")),
                    MediaRequest(id = 202, status = 1, requestedBy = User(id = 9, username = "Other"), media = MediaInfo(title = "Theirs"))
                )
            )
            connectAsRegularUser()

            viewModel.cancelRequest(202)
            assertNull(viewModel.uiState.value.heldDecision)

            viewModel.cancelRequest(201)
            assertEquals(listOf(202), viewModel.uiState.value.visibleRequests.map { it.id })
            viewModel.undoDecision()
            waitForDecision()
            assertTrue(repository.deleteCalls.isEmpty())

            viewModel.cancelRequest(201)
            waitForDecision()
            assertEquals(listOf(201), repository.deleteCalls)
            assertFalse(viewModel.uiState.value.requests.any { it.id == 201 })
        }

    @Test
    fun `declineRequest forwards trimmed reason to repository`() = runTest(mainDispatcherRule.testDispatcher) {
        connect()

        viewModel.declineRequest(102, "  Already on Plex  ")
        waitForDecision()

        assertEquals(listOf(102), repository.declineCalls)
        assertEquals("Already on Plex", repository.declineReasons[102])
    }

    @Test
    fun `DECLINED filter queries declined API value`() = runTest {
        connect()

        viewModel.selectFilter(RequestFilter.DECLINED)

        assertEquals(RequestFilter.DECLINED, viewModel.uiState.value.filter)
        assertEquals("declined" to null, repository.requestQueries.last())
    }

    @Test
    fun `loadMoreRequests appends next page and deduplicates`() = runTest {
        val page1 = (1..25).map { MediaRequest(id = it, status = 1, media = MediaInfo(title = "Req $it")) }
        val page2 = listOf(
            MediaRequest(id = 25, status = 1, media = MediaInfo(title = "Req 25")),
            MediaRequest(id = 26, status = 1, media = MediaInfo(title = "Req 26"))
        )
        repository.getAllRequestsHandler = { _, skip, _, _ ->
            Result.success(if (skip == 0) page1 else page2)
        }
        connect()

        assertTrue(viewModel.uiState.value.hasMore)
        viewModel.loadMoreRequests()

        assertEquals(26, viewModel.uiState.value.requests.size)
        assertFalse(viewModel.uiState.value.hasMore)
        assertFalse(viewModel.uiState.value.isLoadingMore)
    }

    @Test
    fun `loading requests saves widget snapshot`() = runTest {
        connect()

        val snapshot = repository.savedWidgetSnapshots.last()
        assertTrue(snapshot.isConfigured)
        assertTrue(snapshot.canManage)
        assertEquals(3, snapshot.pendingCount)
        assertEquals(3, snapshot.items.size)
        assertEquals("Oppenheimer", snapshot.items.first().title)
    }

    @Test
    fun `changing server sends the held decision first`() = runTest(mainDispatcherRule.testDispatcher) {
        connect()
        runCurrent()
        viewModel.approveRequest(101)

        viewModel.finishDecisions()
        repository.serverConfigFlow.value = ServerConfig("http://other:5055", "key", id = "other")
        runCurrent()

        assertEquals(listOf(101), repository.approveCalls)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `a decision that fails while changing server is reported`() = runTest(mainDispatcherRule.testDispatcher) {
        connect()
        runCurrent()
        repository.approveRequestResult = Result.failure(Exception("No permission"))
        viewModel.approveRequest(101)

        viewModel.finishDecisions()
        repository.serverConfigFlow.value = ServerConfig("http://other:5055", "key", id = "other")
        runCurrent()

        assertEquals("Oppenheimer: No permission", viewModel.uiState.value.error)
    }

    @Test
    fun `the widget keeps showing pending requests when another filter is open`() = runTest {
        connect()
        val before = repository.savedWidgetSnapshots.size

        viewModel.selectFilter(RequestFilter.DECLINED)

        assertEquals(before, repository.savedWidgetSnapshots.size)
    }
}
