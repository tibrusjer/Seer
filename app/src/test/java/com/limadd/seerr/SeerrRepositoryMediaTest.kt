package com.limadd.seerr

import com.limadd.seerr.data.model.Genre
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaRequestCreateRequest
import com.limadd.seerr.data.model.MediaRequestCreateResponse
import com.limadd.seerr.data.model.MediaResult
import com.limadd.seerr.data.model.MediaSearchResponse
import com.limadd.seerr.data.model.Season
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SeerrRepositoryMediaTest {

    private lateinit var repository: FakeSeerrRepository

    @Before
    fun setUp() {
        repository = FakeSeerrRepository()
    }

    @Test
    fun getTrending_returnsTrendingMedia() = runTest {
        val trendingItems = listOf(
            MediaResult(id = 1, title = "Dune: Part Two", mediaType = "movie"),
            MediaResult(id = 2, name = "The Last of Us", mediaType = "tv")
        )
        repository.getTrendingResult = Result.success(MediaSearchResponse(results = trendingItems))

        val result = repository.getTrending(page = 1)

        assertTrue(result.isSuccess)
        val response = result.getOrNull()
        assertNotNull(response)
        assertEquals(2, response?.results?.size)
        assertEquals("Dune: Part Two", response?.results?.first()?.displayTitle)
    }

    @Test
    fun getDiscoverMovies_returnsMoviesOnly() = runTest {
        val movies = listOf(
            MediaResult(id = 10, title = "Oppenheimer", mediaType = "movie")
        )
        repository.getDiscoverMoviesResult = Result.success(MediaSearchResponse(results = movies))

        val result = repository.getDiscoverMovies()

        assertTrue(result.isSuccess)
        assertEquals("Oppenheimer", result.getOrNull()?.results?.first()?.displayTitle)
    }

    @Test
    fun getDiscoverTv_returnsTvOnly() = runTest {
        val tvShows = listOf(
            MediaResult(id = 20, name = "The Bear", mediaType = "tv")
        )
        repository.getDiscoverTvResult = Result.success(MediaSearchResponse(results = tvShows))

        val result = repository.getDiscoverTv()

        assertTrue(result.isSuccess)
        assertEquals("The Bear", result.getOrNull()?.results?.first()?.displayTitle)
    }

    @Test
    fun searchMedia_returnsFilteredResults() = runTest {
        val searchResults = listOf(
            MediaResult(id = 5, title = "Barbie", mediaType = "movie")
        )
        repository.searchMediaResult = Result.success(MediaSearchResponse(results = searchResults))

        val result = repository.searchMedia(query = "Barbie")

        assertTrue(result.isSuccess)
        assertEquals("Barbie", repository.lastSearchQuery)
        assertEquals("Barbie", result.getOrNull()?.results?.first()?.displayTitle)
    }

    @Test
    fun getMovieDetails_returnsMovieDetailsWithFormattedRuntimeAndYear() = runTest {
        val movieDetails = MediaDetails(
            id = 4,
            title = "Dune: Part Two",
            releaseDate = "2024-03-01",
            runtime = 166,
            genres = listOf(Genre(id = 1, name = "Sci-Fi"))
        )
        repository.getMovieDetailsResult = Result.success(movieDetails)

        val result = repository.getMovieDetails(id = 4)

        assertTrue(result.isSuccess)
        val details = result.getOrNull()
        assertEquals("Dune: Part Two", details?.displayTitle)
        assertEquals("2024", details?.releaseYear)
        assertEquals("2h 46m", details?.formattedRuntime)
    }

    @Test
    fun getTvDetails_returnsTvDetailsWithSeasons() = runTest {
        val tvDetails = MediaDetails(
            id = 2,
            name = "The Last of Us",
            firstAirDate = "2023-01-15",
            seasons = listOf(
                Season(id = 1, seasonNumber = 1, name = "Season 1"),
                Season(id = 2, seasonNumber = 2, name = "Season 2")
            )
        )
        repository.getTvDetailsResult = Result.success(tvDetails)

        val result = repository.getTvDetails(id = 2)

        assertTrue(result.isSuccess)
        val details = result.getOrNull()
        assertEquals("The Last of Us", details?.displayTitle)
        assertEquals("2023", details?.releaseYear)
        assertEquals(2, details?.seasons?.size)
    }

    @Test
    fun createRequest_submitsRequestPayloadAndReturnsResponse() = runTest {
        val requestPayload = MediaRequestCreateRequest(
            mediaType = "tv",
            mediaId = 2,
            seasons = listOf(1, 2),
            is4k = false
        )
        val responseMock = MediaRequestCreateResponse(id = 99, status = 1, type = "tv")
        repository.createRequestResult = Result.success(responseMock)

        val result = repository.createRequest(requestPayload)

        assertTrue(result.isSuccess)
        assertEquals(1, repository.createRequestCalls.size)
        assertEquals("tv", repository.createRequestCalls.first().mediaType)
        assertEquals(listOf(1, 2), repository.createRequestCalls.first().seasons)
        assertEquals(99, result.getOrNull()?.id)
    }

    @Test
    fun mediaResult_posterAndBackdropUrls_formattedCorrectly() {
        val item = MediaResult(
            posterPath = "/poster.jpg",
            backdropPath = "/backdrop.jpg"
        )
        assertEquals("https://image.tmdb.org/t/p/w500/poster.jpg", item.getFullPosterUrl())
        assertEquals("https://image.tmdb.org/t/p/w1280/backdrop.jpg", item.getFullBackdropUrl())
    }
}
