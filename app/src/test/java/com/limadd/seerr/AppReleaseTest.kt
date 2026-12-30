package com.limadd.seerr

import com.limadd.seerr.data.model.AppRelease
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppReleaseTest {

    @Test
    fun `only a higher version is an update`() {
        assertTrue(AppRelease("v1.1").isNewerThan("1.0"))
        assertTrue(AppRelease("V1.2").isNewerThan("1.1"))
        assertTrue(AppRelease("v1.10").isNewerThan("1.9"))
        assertTrue(AppRelease("v1.1.1").isNewerThan("1.1"))
        assertTrue(AppRelease("v2.0").isNewerThan("1.9.9"))

        assertFalse(AppRelease("v1.1").isNewerThan("1.1"))
        assertFalse(AppRelease("v1.1.0").isNewerThan("1.1"))
        assertFalse(AppRelease("v1.1").isNewerThan("1.2"))
    }

    @Test
    fun `finds the APK among the files`() {
        val apk = AppRelease.Asset("Seer-1.1.apk", "https://example.com/Seer-1.1.apk")
        val other = AppRelease.Asset("checksums.txt", "https://example.com/checksums.txt")

        assertEquals(apk, AppRelease("v1.1", assets = listOf(other, apk)).apk)
        assertNull(AppRelease("v1.1", assets = listOf(other)).apk)
    }

    @Test
    fun `notes leave out what is below the line`() {
        assertEquals("- New logo", AppRelease("v1.1", body = "- New logo\r\n\r\n---\r\nHow to install").notes)
        assertEquals("", AppRelease("v1.1").notes)
    }
}
