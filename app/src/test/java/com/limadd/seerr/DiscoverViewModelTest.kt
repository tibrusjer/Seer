package com.limadd.seerr

import com.limadd.seerr.data.local.ServerConfig
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.model.MediaSearchResponse
import com.limadd.seerr.ui.viewmodel.DiscoverViewModel
import kotlinx.coroutines.CompletableDeferred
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
            serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "api_key")
            getTrendingResult = Result.success(MediaSearchResponse(results = sampleTrending))
            getDiscoverMoviesResult = Result.success(MediaSearchResponse(results = sampleMovies))
            getDiscoverTvResult = Result.success(MediaSearchResponse(results = sampleTv))
        }
        viewModel = DiscoverViewModel(repository)
    }

    @Test
    fun unconfiguredServer_doesNotLoadDiscoverMedia() = runTest {
        val unconfiguredRepo = FakeSeerrRepository()
        val vm = DiscoverViewModel(unconfiguredRepo)
        assertTrue(vm.uiState.value.trending.isEmpty())
        assertFalse(vm.uiState.value.isDiscoverLoading)
        assertNull(vm.uiState.value.discoverError)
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
            serverConfigFlow.value = ServerConfig("http://seerr.local:5055", "api_key")
            getTrendingResult = Result.failure(RuntimeException("Network error"))
        }
        val vm = DiscoverViewModel(failedRepo)
        val state = vm.uiState.value

        assertEquals("Network error", state.discoverError)
    }

    @Test
    fun loadDiscoverMedia_surfacesMovieErrorWhenTrendingSucceeds() = runTest {
        repository.getDiscoverMoviesResult = Result.failure(RuntimeException("Movies unavailable"))

        viewModel.loadDiscoverMedia()

        assertEquals("Movies unavailable", viewModel.uiState.value.discoverError)
        assertEquals(1, viewModel.uiState.value.trending.size)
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
    fun clearSearch_cancelsInFlightSearchSoStaleResultsDoNotOverwrite() = runTest {
        val gate = CompletableDeferred<Result<MediaSearchResponse>>()
        repository.searchMediaHandler = { _, _ -> gate.await() }

        viewModel.searchMedia("SlowQuery")
        assertTrue(viewModel.uiState.value.isSearchLoading)

        viewModel.clearSearch()
        gate.complete(Result.success(MediaSearchResponse(results = listOf(MediaResult(id = 9, title = "Stale")))))

        assertEquals("", viewModel.uiState.value.searchQuery)
        assertTrue(viewModel.uiState.value.searchResults.isEmpty())
        assertFalse(viewModel.uiState.value.hasSearched)
        assertFalse(viewModel.uiState.value.isSearchLoading)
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
    fun loadNextMoviesPage_appendsAndDeduplicatesResults() = runTest {
        repository.discoverMoviesHandler = { page ->
            when (page) {
                1 -> Result.success(
                    MediaSearchResponse(
                        page = 1,
                        totalPages = 2,
                        results = listOf(
                            MediaResult(id = 10, title = "Movie 10", mediaType = "movie"),
                            MediaResult(id = 11, title = "Movie 11", mediaType = "movie")
                        )
                    )
                )
                else -> Result.success(
                    MediaSearchResponse(
                        page = 2,
                        totalPages = 2,
                        results = listOf(
                            MediaResult(id = 11, title = "Movie 11", mediaType = "movie"),
                            MediaResult(id = 12, title = "Movie 12", mediaType = "movie")
                        )
                    )
                )
            }
        }

        viewModel.loadDiscoverMedia()
        assertTrue(viewModel.uiState.value.canLoadMoreMovies)

        viewModel.loadNextMoviesPage()
        val state = viewModel.uiState.value
        assertEquals(listOf(10, 11, 12), state.popularMovies.map { it.id })
        assertEquals(2, state.moviesPage)
        assertFalse(state.canLoadMoreMovies)
    }

    @Test
    fun loadNextSearchPage_appendsAndDeduplicatesResults() = runTest {
        repository.searchMediaHandler = { _, page ->
            when (page) {
                1 -> Result.success(
                    MediaSearchResponse(
                        page = 1,
                        totalPages = 2,
                        results = listOf(MediaResult(id = 20, title = "Search 20", mediaType = "movie"))
                    )
                )
                else -> Result.success(
                    MediaSearchResponse(
                        page = 2,
                        totalPages = 2,
                        results = listOf(
                            MediaResult(id = 20, title = "Search 20", mediaType = "movie"),
                            MediaResult(id = 21, title = "Search 21", mediaType = "tv")
                        )
                    )
                )
            }
        }

        viewModel.onSearchQueryChanged("Search")
        viewModel.searchMedia("Search")
        assertTrue(viewModel.uiState.value.canLoadMoreSearch)

        viewModel.loadNextSearchPage()
        val state = viewModel.uiState.value
        assertEquals(listOf(20, 21), state.searchResults.map { it.id })
        assertEquals(2, state.searchPage)
        assertFalse(state.canLoadMoreSearch)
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
