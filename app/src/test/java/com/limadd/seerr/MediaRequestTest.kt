package com.limadd.seerr

import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.RequestStatus
import com.limadd.seerr.data.model.User
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaRequestTest {

    @Test
    fun `statusEnum resolves correctly from status code`() {
        val pendingRequest = MediaRequest(id = 1, status = 1)
        val approvedRequest = MediaRequest(id = 2, status = 2)
        val declinedRequest = MediaRequest(id = 3, status = 3)

        assertEquals(RequestStatus.PENDING, pendingRequest.statusEnum)
        assertEquals(RequestStatus.APPROVED, approvedRequest.statusEnum)
        assertEquals(RequestStatus.DECLINED, declinedRequest.statusEnum)
    }

    @Test
    fun `title returns media title or name`() {
        val movieRequest = MediaRequest(
            id = 1,
            media = MediaInfo(title = "Oppenheimer")
        )
        assertEquals("Oppenheimer", movieRequest.title)

        val tvRequest = MediaRequest(
            id = 2,
            media = MediaInfo(name = "The Last of Us")
        )
        assertEquals("The Last of Us", tvRequest.title)
    }

    @Test
    fun `requestedByName returns username or fallback`() {
        val requestWithUser = MediaRequest(
            id = 1,
            requestedBy = User(id = 10, username = "Alex K")
        )
        assertEquals("Alex K", requestWithUser.requestedByName)

        val requestWithoutUser = MediaRequest(id = 2)
        assertEquals("Unknown User", requestWithoutUser.requestedByName)
    }
}
