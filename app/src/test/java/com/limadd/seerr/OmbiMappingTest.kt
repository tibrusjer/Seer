package com.limadd.seerr

import com.limadd.seerr.data.model.Availability
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.model.movieAvailability
import com.limadd.seerr.data.model.seasonAvailability
import com.limadd.seerr.data.remote.ombi.OmbiMovie
import com.limadd.seerr.data.remote.ombi.OmbiMovieRequest
import com.limadd.seerr.data.remote.ombi.OmbiSearchResult
import com.limadd.seerr.data.remote.ombi.OmbiShow
import com.limadd.seerr.data.remote.ombi.OmbiShowRequest
import com.limadd.seerr.data.remote.ombi.OmbiUser
import com.limadd.seerr.data.repository.OmbiRequestId
import com.limadd.seerr.data.repository.toMediaDetails
import com.limadd.seerr.data.repository.toMediaRequest
import com.limadd.seerr.data.repository.toMediaRequests
import com.limadd.seerr.data.repository.toMediaResult
import com.limadd.seerr.data.repository.toNewRequest
import com.limadd.seerr.data.repository.toUser
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The JSON is shortened from answers of Ombi 4.53.10. */
class OmbiMappingTest {

    private inline fun <reified T> parse(json: String): T =
        Moshi.Builder().build().adapter(T::class.java).fromJson(json)!!

    private fun movie(flags: String): MediaInfo? = parse<OmbiMovie>("""{"id":1,"title":"Dune",$flags}""").toMediaDetails().mediaInfo

    @Test
    fun `request ids of movies, shows and 4K don't collide`() {
        val ids = OmbiRequestId.Kind.entries.map { OmbiRequestId(7, it) }
        assertEquals(3, ids.map { it.appId }.distinct().size)
        ids.forEach { assertEquals(it, OmbiRequestId.fromAppId(it.appId)) }
    }

    @Test
    fun `movie status`() {
        fun status(flags: String) = movie(flags).movieAvailability(is4k = false)

        assertEquals(Availability.REQUESTABLE, status(""""requested":false,"approved":false,"available":false"""))
        assertEquals(Availability.PENDING, status(""""requested":true,"approved":false,"available":false,"denied":null"""))
        assertEquals(Availability.PROCESSING, status(""""requested":true,"approved":true,"available":false"""))
        assertEquals(Availability.AVAILABLE, status(""""requested":false,"approved":false,"available":true"""))
        // Ombi refuses to request it again
        assertEquals(Availability.DECLINED, status(""""requested":true,"approved":false,"available":false,"denied":true"""))
    }

    @Test
    fun `a movie requested only in 4K can still be requested normally`() {
        val media = movie(
            """"requested":false,"approved":true,"available":false,"has4KRequest":false,"approved4K":true,"requestedDate4k":"2026-12-30T02:48:50.0184398Z""""
        )
        assertEquals(Availability.REQUESTABLE, media.movieAvailability(is4k = false))
        assertEquals(Availability.PROCESSING, media.movieAvailability(is4k = true))
    }

    private val show = parse<OmbiShow>(
        """{"id":1399,"title":"Game of Thrones","firstAired":"2011-04-17","rating":"8,477","runtime":"0","images":{"original":"/a.jpg"},"seasonRequests":[
            {"seasonNumber":1,"episodes":[{"episodeNumber":1,"requested":true,"approved":true},{"episodeNumber":2,"requested":false}]},
            {"seasonNumber":2,"episodes":[{"episodeNumber":1,"requested":true},{"episodeNumber":2,"available":true}]},
            {"seasonNumber":3,"episodes":[{"episodeNumber":1,"requested":true,"denied":true}]},
            {"seasonNumber":4,"episodes":[{"episodeNumber":1,"available":true}]}]}"""
    )

    @Test
    fun `season status follows the episodes`() {
        val details = show.toMediaDetails()
        assertEquals(
            listOf(Availability.REQUESTABLE, Availability.PENDING, Availability.DECLINED, Availability.AVAILABLE),
            (1..4).map { details.mediaInfo.seasonAvailability(it, is4k = false) }
        )
        assertEquals(8.477, details.voteAverage!!, 0.0)
        assertEquals("/a.jpg", details.posterPath)
        assertNull(details.runtime)
    }

    @Test
    fun `asks only for episodes that are missing`() {
        val request = show.toNewRequest(1399, listOf(1))
        assertFalse(request.requestAll)
        assertEquals(listOf(1), request.seasons.map { it.seasonNumber })
        assertEquals(listOf(2), request.seasons.single().episodes.map { it.episodeNumber })
        assertTrue(show.toNewRequest(1399, null).requestAll)
    }

    @Test
    fun `one Ombi movie request can hold a normal and a 4K request`() {
        val both = parse<OmbiMovieRequest>(
            """{"id":6,"theMovieDbId":27205,"title":"Inception","requestedDate":"2026-12-30T03:08:24.115367Z","requestedDate4k":"2026-12-30T03:09:23.1693481Z","approved":true,"available":false,"approved4K":false,"requestedUserId":"24fd","requestedUser":{"id":"24fd","userName":"bob","alias":""}}"""
        )
        val (normal, in4k) = both.toMediaRequests()
        assertEquals(RequestProgress.APPROVED, normal.progress)
        assertEquals("2026-12-30T03:08:24.115Z", normal.createdAt)
        assertEquals("bob", normal.requestedByName)
        assertEquals(RequestProgress.PENDING, in4k.progress)
        assertTrue(in4k.is4k == true)

        val only4k = both.copy(requestedDate = "0001-01-01T00:00:00Z").toMediaRequests()
        assertEquals(listOf(in4k.id), only4k.map { it.id })
    }

    @Test
    fun `show request`() {
        val request = parse<OmbiShowRequest>(
            """{"id":66733,"parentRequestId":1,"parentRequest":{"id":1,"externalProviderId":1399,"title":"Game of Thrones","posterPath":"/p.jpg","releaseDate":"2011-04-17T00:00:00Z"},"requestedDate":"2026-12-30T02:48:48","requestedUserId":"24fd","available":true,"seasonRequests":[{"seasonNumber":1},{"seasonNumber":2}]}"""
        ).toMediaRequest()
        assertEquals("tv", request.type)
        assertEquals("Game of Thrones", request.title)
        assertEquals(1399, request.media?.tmdbId)
        assertEquals("Seasons 1-2", request.seasonsText)
        assertEquals(RequestProgress.AVAILABLE, request.progress)
        assertEquals("2026-12-30T02:48:48.000Z", request.createdAt)
    }

    @Test
    fun `roles become permissions`() {
        fun user(vararg roles: String) = parse<OmbiUser>(
            """{"id":"x","userName":"bob","claims":[{"value":"Disabled","enabled":false},${roles.joinToString { """{"value":"$it","enabled":true}""" }}]}"""
        ).toUser()

        assertTrue(user("Admin").canManageRequests)
        assertTrue(user("PowerUser").canManageRequests)
        assertFalse(user("PowerUser").canRequest("movie", is4k = false))
        val requester = user("RequestMovie", "AutoApproveTv")
        assertFalse(requester.canManageRequests)
        assertTrue(requester.canRequest("movie", is4k = false))
        assertTrue(requester.canRequest("tv", is4k = false))
        assertFalse(requester.canRequest("movie", is4k = true))
    }

    @Test
    fun `search results lose the year in the title`() {
        val movie = OmbiSearchResult(id = "438631", mediaType = "movie", title = "Dune (2021)").toMediaResult()!!
        assertEquals("Dune", movie.displayTitle)
        assertEquals("2021", movie.releaseYear)
        assertEquals("Fifty (50)", OmbiSearchResult("1", "tv", "Fifty (50)").toMediaResult()?.displayTitle)
        assertNull(OmbiSearchResult(id = "5", mediaType = "person", title = "Someone").toMediaResult())
    }
}
