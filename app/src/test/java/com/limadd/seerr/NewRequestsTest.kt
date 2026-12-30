package com.limadd.seerr

import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.User
import com.limadd.seerr.notification.unseenRequests
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewRequestsTest {

    private val requests = listOf(
        MediaRequest(id = 12, requestedBy = User(id = 2)),
        MediaRequest(id = 11, requestedBy = User(id = 1)),
        MediaRequest(id = 10, requestedBy = User(id = 3)),
        MediaRequest(id = 9, requestedBy = User(id = 2))
    )

    @Test
    fun `returns only unseen requests from other users, oldest first`() {
        assertEquals(listOf(10, 12), requests.unseenRequests(ownUserId = 1, lastSeenId = 9).map { it.id })
    }

    @Test
    fun `returns nothing on the first check`() {
        assertTrue(requests.unseenRequests(ownUserId = 1, lastSeenId = null).isEmpty())
    }

    @Test
    fun `only admins and request managers can manage requests`() {
        assertTrue(User(permissions = 2).canManageRequests)
        assertTrue(User(permissions = 16 or 32).canManageRequests)
        assertFalse(User(permissions = 32).canManageRequests)
        assertFalse(User(permissions = null).canManageRequests)
    }
}
