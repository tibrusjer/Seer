package com.limadd.seerr

import com.limadd.seerr.data.local.ServerConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerConfigTest {

    @Test
    fun `isValid returns true when serverUrl and apiKey are non-blank`() {
        val config = ServerConfig(serverUrl = "http://localhost:5055", apiKey = "test-api-key")
        assertTrue(config.isValid)
    }

    @Test
    fun `isValid returns false when apiKey is blank`() {
        val config = ServerConfig(serverUrl = "http://localhost:5055", apiKey = "")
        assertFalse(config.isValid)
    }

    @Test
    fun `formattedBaseUrl adds http scheme and trailing slash if missing`() {
        val config = ServerConfig(serverUrl = "192.168.1.100:5055")
        assertEquals("http://192.168.1.100:5055/", config.formattedBaseUrl)
    }

    @Test
    fun `formattedBaseUrl preserves https and appends trailing slash`() {
        val config = ServerConfig(serverUrl = "https://seerr.example.com")
        assertEquals("https://seerr.example.com/", config.formattedBaseUrl)
    }
}
