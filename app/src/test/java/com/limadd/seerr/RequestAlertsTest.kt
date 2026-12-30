package com.limadd.seerr

import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.PublicSettings
import com.limadd.seerr.data.model.PushPayload
import com.limadd.seerr.data.model.RequestProgress
import com.limadd.seerr.data.model.SeasonStatus
import com.limadd.seerr.notification.progressUpdates
import com.limadd.seerr.notification.toNotification
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestAlertsTest {

    private val pending = MediaRequest(id = 5, status = 1)
    private val approved = MediaRequest(id = 5, status = 2)
    private val declined = MediaRequest(id = 5, status = 3)
    private val available = MediaRequest(id = 5, status = 5, createdAt = "2026-12-30T12:00:00.000Z", media = MediaInfo(status = 5))

    @Test
    fun `first check only takes stock`() {
        assertTrue(listOf(available, declined).progressUpdates(null, null).isEmpty())
    }

    @Test
    fun `tells about each step once`() {
        val wasPending = mapOf(5 to "PENDING")
        assertTrue(listOf(pending).progressUpdates(wasPending, null).isEmpty())
        assertEquals(listOf(approved), listOf(approved).progressUpdates(wasPending, null))
        assertEquals(listOf(declined), listOf(declined).progressUpdates(wasPending, null))
        assertEquals(listOf(available), listOf(available).progressUpdates(mapOf(5 to "APPROVED"), null))
        assertTrue(listOf(available).progressUpdates(mapOf(5 to "AVAILABLE"), null).isEmpty())
    }

    @Test
    fun `automatic approval of a new request isn't news but its arrival is`() {
        val known = mapOf(4 to "AVAILABLE")
        assertTrue(listOf(approved).progressUpdates(known, "2026-12-30T11:00:00.000Z").isEmpty())
        assertEquals(listOf(available), listOf(available).progressUpdates(known, "2026-12-30T11:00:00.000Z"))
        // An older request that wasn't in the previous list
        assertTrue(listOf(available).progressUpdates(known, "2026-12-30T13:00:00.000Z").isEmpty())
    }

    @Test
    fun `push payload from Seerr becomes a notification`() {
        val adapter = Moshi.Builder().build().adapter(PushPayload::class.java)
        val payload = adapter.fromJson(
            """{"notificationType":"MEDIA_PENDING","subject":"Dune (2021)","message":"Approval is required for a new movie request:","image":"x","requestId":12,"actionUrl":"/movie/1","pendingRequestsCount":2,"isAdmin":true}"""
        )!!

        val notification = payload.toNotification()!!
        assertEquals(12, notification.requestId)
        assertEquals("New request: Dune (2021)", notification.title)
        assertTrue(notification.needsDecision)
        assertNull(notification.progress)

        val update = payload.copy(notificationType = "MEDIA_AVAILABLE").toNotification()!!
        assertEquals(RequestProgress.AVAILABLE, update.progress)
        assertFalse(update.needsDecision)
        assertNull(PushPayload(notificationType = "ISSUE_CREATED").toNotification())
    }

    @Test
    fun `public settings use Seerr's names`() {
        val settings = Moshi.Builder().build().adapter(PublicSettings::class.java).fromJson(
            """{"initialized":true,"movie4kEnabled":true,"series4kEnabled":false,"partialRequestsEnabled":false,"enableSpecialEpisodes":true,"vapidPublic":"key","enablePushRegistration":true}"""
        )!!
        assertTrue(settings.movie4kEnabled)
        assertFalse(settings.partialRequestsEnabled)
        assertTrue(settings.webPushEnabled)
        assertEquals("key", settings.vapidPublic)
    }

    @Test
    fun `requested seasons are summed up`() {
        fun text(vararg seasons: Int) =
            MediaRequest(id = 1, seasons = seasons.map { SeasonStatus(seasonNumber = it) }).seasonsText

        assertNull(text())
        assertEquals("Season 2", text(2))
        assertEquals("Seasons 1-3, 5", text(5, 1, 2, 3))
        assertEquals("Season 1, Specials", text(0, 1))
        assertEquals("Specials", text(0))
    }
}
