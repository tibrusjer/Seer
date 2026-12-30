package com.limadd.seerr

import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaRequestCreateResponse
import com.limadd.seerr.data.model.Season
import com.limadd.seerr.ui.viewmodel.MediaDetailsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MediaDetailsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeSeerrRepository
    private lateinit var viewModel: MediaDetailsViewModel

    @Before
    fun setUp() {
        repository = FakeSeerrRepository()
        viewModel = MediaDetailsViewModel(repository)
    }

    @Test
    fun loadMediaDetails_forMovie_fetchesMovieDetails() = runTest {
        val movieDetails = MediaDetails(id = 10, title = "Oppenheimer", runtime = 180)
        repository.getMovieDetailsResult = Result.success(movieDetails)

        viewModel.loadMediaDetails(mediaId = 10, mediaType = "movie")

        val state = viewModel.uiState.value
        assertFalse(state.isLoadingDetails)
        assertEquals("movie", state.mediaType)
        assertEquals(10, state.mediaId)
        assertNotNull(state.mediaDetails)
        assertEquals("Oppenheimer", state.mediaDetails?.displayTitle)
        assertNull(state.detailsError)
    }

    @Test
    fun loadMediaDetails_forTv_fetchesTvDetails() = runTest {
        val tvDetails = MediaDetails(
            id = 20,
            name = "The Last of Us",
            seasons = listOf(
                Season(id = 1, seasonNumber = 1, name = "Season 1"),
                Season(id = 2, seasonNumber = 2, name = "Season 2")
            )
        )
        repository.getTvDetailsResult = Result.success(tvDetails)

        viewModel.loadMediaDetails(mediaId = 20, mediaType = "tv")

        val state = viewModel.uiState.value
        assertFalse(state.isLoadingDetails)
        assertEquals("tv", state.mediaType)
        assertEquals(20, state.mediaId)
        assertEquals(2, state.mediaDetails?.seasons?.size)
        assertNull(state.detailsError)
    }

    @Test
    fun toggleSeasonSelection_togglesIndividualSeasons() = runTest {
        viewModel.toggleSeasonSelection(1)
        assertTrue(viewModel.uiState.value.selectedSeasons.contains(1))

        viewModel.toggleSeasonSelection(1)
        assertFalse(viewModel.uiState.value.selectedSeasons.contains(1))
    }

    @Test
    fun selectAllSeasons_selectsAndDeselectsAll() = runTest {
        val seasons = listOf(1, 2, 3)

        viewModel.selectAllSeasons(seasons)
        assertTrue(viewModel.uiState.value.isSelectAllSeasons)
        assertEquals(setOf(1, 2, 3), viewModel.uiState.value.selectedSeasons)

        viewModel.selectAllSeasons(seasons)
        assertFalse(viewModel.uiState.value.isSelectAllSeasons)
        assertTrue(viewModel.uiState.value.selectedSeasons.isEmpty())
    }

    @Test
    fun toggleIs4k_flipsFlag() = runTest {
        assertFalse(viewModel.uiState.value.is4k)
        viewModel.toggleIs4k()
        assertTrue(viewModel.uiState.value.is4k)
    }

    @Test
    fun submitRequest_forMovie_submitsCorrectPayload() = runTest {
        repository.createRequestResult = Result.success(MediaRequestCreateResponse(id = 555, status = 1))

        viewModel.loadMediaDetails(mediaId = 10, mediaType = "movie")
        viewModel.submitRequest()

        val calls = repository.createRequestCalls
        assertEquals(1, calls.size)
        val payload = calls.first()
        assertEquals("movie", payload.mediaType)
        assertEquals(10, payload.mediaId)
        assertNull(payload.seasons)

        val state = viewModel.uiState.value
        assertTrue(state.requestSubmissionSuccess)
        assertFalse(state.isSubmittingRequest)
        assertEquals(555, state.createdRequest?.id)
    }

    @Test
    fun submitRequest_forTvWithSelectedSeasons_submitsSeasonsList() = runTest {
        repository.createRequestResult = Result.success(MediaRequestCreateResponse(id = 777, status = 1))

        viewModel.loadMediaDetails(mediaId = 20, mediaType = "tv")
        viewModel.toggleSeasonSelection(1)
        viewModel.toggleSeasonSelection(2)
        viewModel.submitRequest()

        val payload = repository.createRequestCalls.last()
        assertEquals("tv", payload.mediaType)
        assertEquals(20, payload.mediaId)
        assertEquals(listOf(1, 2), payload.seasons)
    }

    @Test
    fun submitRequest_handlesFailure() = runTest {
        repository.createRequestResult = Result.failure(RuntimeException("Submission failed"))

        viewModel.loadMediaDetails(mediaId = 10, mediaType = "movie")
        viewModel.submitRequest()

        val state = viewModel.uiState.value
        assertFalse(state.requestSubmissionSuccess)
        assertEquals("Submission failed", state.requestSubmissionError)
    }
}
