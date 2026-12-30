package com.limadd.seerr

import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.model.MediaSearchResponse
import com.limadd.seerr.ui.viewmodel.DiscoverViewModel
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
class DiscoverViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeSeerrRepository
    private lateinit var viewModel: DiscoverViewModel

    private val sampleTrending = listOf(
        MediaResult(id = 1, title = "Dune: Part Two", mediaType = "movie")
    )
    private val sampleMovies = listOf(
        MediaResult(id = 2, title = "Oppenheimer", mediaType = "movie")
    )
    private val sampleTv = listOf(
        MediaResult(id = 3, name = "The Last of Us", mediaType = "tv")
    )

    @Before
    fun setUp() {
        repository = FakeSeerrRepository().apply {
            getTrendingResult = Result.success(MediaSearchResponse(results = sampleTrending))
            getDiscoverMoviesResult = Result.success(MediaSearchResponse(results = sampleMovies))
            getDiscoverTvResult = Result.success(MediaSearchResponse(results = sampleTv))
        }
        viewModel = DiscoverViewModel(repository)
    }

    @Test
    fun loadDiscoverMedia_populatesTrendingAndPopularMedia_onSuccess() = runTest {
        val state = viewModel.uiState.value

        assertFalse(state.isDiscoverLoading)
        assertEquals(1, state.trending.size)
        assertEquals("Dune: Part Two", state.trending.first().displayTitle)
        assertEquals(1, state.popularMovies.size)
        assertEquals("Oppenheimer", state.popularMovies.first().displayTitle)
        assertEquals(1, state.popularTv.size)
        assertEquals("The Last of Us", state.popularTv.first().displayTitle)
        assertNull(state.discoverError)
    }

    @Test
    fun loadDiscoverMedia_handlesFailure() = runTest {
        val failedRepo = FakeSeerrRepository().apply {
            getTrendingResult = Result.failure(RuntimeException("Network error"))
        }
        val vm = DiscoverViewModel(failedRepo)
        val state = vm.uiState.value

        assertEquals("Network error", state.discoverError)
    }

    @Test
    fun searchMedia_executesQueryAndUpdatesState() = runTest {
        val searchResults = listOf(
            MediaResult(id = 4, title = "Dune", mediaType = "movie")
        )
        repository.searchMediaResult = Result.success(MediaSearchResponse(results = searchResults))

        viewModel.searchMedia("Dune")

        assertEquals("Dune", repository.lastSearchQuery)
        val state = viewModel.uiState.value
        assertFalse(state.isSearchLoading)
        assertEquals(1, state.searchResults.size)
        assertEquals("Dune", state.searchResults.first().displayTitle)
        assertNull(state.searchError)
    }

    @Test
    fun searchMedia_blankQuery_clearsSearchResults() = runTest {
        viewModel.searchMedia("")

        val state = viewModel.uiState.value
        assertTrue(state.searchResults.isEmpty())
        assertFalse(state.isSearchLoading)
    }

    @Test
    fun onSearchQueryChanged_updatesQueryStateFlow() = runTest {
        viewModel.onSearchQueryChanged("Spider-Man")

        assertEquals("Spider-Man", viewModel.searchQuery.value)
        assertEquals("Spider-Man", viewModel.uiState.value.searchQuery)
    }

    @Test
    fun clearSearch_resetsQueryAndResults() = runTest {
        viewModel.onSearchQueryChanged("Barbie")
        viewModel.clearSearch()

        assertEquals("", viewModel.searchQuery.value)
        assertEquals("", viewModel.uiState.value.searchQuery)
        assertTrue(viewModel.uiState.value.searchResults.isEmpty())
    }

    @Test
    fun recentlyRequested_looksUpTitlesAndSkipsDuplicates() = runTest {
        repository.getAllRequestsResult = Result.success(
            listOf(
                MediaRequest(id = 12, type = "tv", media = MediaInfo(id = 1, tmdbId = 50, status = 2)),
                MediaRequest(id = 11, type = "tv", media = MediaInfo(id = 1, tmdbId = 50, status = 2)),
                MediaRequest(id = 10, type = "movie", media = MediaInfo(id = 2, tmdbId = 60, status = 5))
            )
        )

        viewModel.loadDiscoverMedia()

        val recent = viewModel.uiState.value.recentlyRequested
        assertEquals(listOf("TV #50", "Movie #60"), recent.map { it.displayTitle })
        assertEquals(listOf(50, 60), recent.map { it.id })
        assertEquals(listOf("tv", "movie"), recent.map { it.effectiveMediaType })
    }

    @Test
    fun recentlyRequested_failureKeepsTheRestOfThePage() = runTest {
        repository.getAllRequestsResult = Result.failure(RuntimeException("No access"))

        viewModel.loadDiscoverMedia()

        val state = viewModel.uiState.value
        assertEquals("No access", state.recentlyRequestedError)
        assertNull(state.discoverError)
        assertEquals(1, state.trending.size)
    }
}
