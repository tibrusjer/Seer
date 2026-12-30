package com.limadd.seerr

import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.repository.withMediaDetails
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RequestDetailsTest {

    @Test
    fun `withMediaDetails deduplicates repeated lookups`() = runTest {
        val repo = FakeSeerrRepository()
        val requests = listOf(
            MediaRequest(id = 1, type = "movie", media = MediaInfo(tmdbId = 10)),
            MediaRequest(id = 2, type = "movie", media = MediaInfo(tmdbId = 10)),
            MediaRequest(id = 3, type = "tv", media = MediaInfo(tmdbId = 20)),
            MediaRequest(id = 4, type = "tv", media = MediaInfo(tmdbId = 20))
        )

        val enriched = repo.withMediaDetails(requests)

        assertEquals(listOf("Movie #10", "Movie #10", "TV #20", "TV #20"), enriched.map { it.title })
        assertEquals(listOf(10), repo.movieDetailsCalls)
        assertEquals(listOf(20), repo.tvDetailsCalls)
    }
}
