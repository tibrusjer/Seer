package com.limadd.seerr

import androidx.datastore.preferences.core.edit
import com.limadd.seerr.data.local.SecretCipher
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.local.WidgetRequestItem
import com.limadd.seerr.data.local.WidgetSnapshot
import com.limadd.seerr.data.model.ServerType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UserPreferencesRepositoryTest {

    private class FakeCipher : SecretCipher {
        private val prefix = "fake:"
        override fun encrypt(plain: String): String =
            if (plain.isEmpty() || plain.startsWith(prefix)) plain else prefix + plain.reversed()

        override fun decrypt(stored: String): String =
            if (stored.startsWith(prefix)) stored.removePrefix(prefix).reversed() else stored
    }

    @Test
    fun `encrypts secrets at rest and reads legacy plaintext values`() = runTest {
        val store = InMemoryPreferencesDataStore()
        val repo = UserPreferencesRepository(store, FakeCipher())

        repo.saveServerConfig("http://seerr.local:5055", "my-api-key", "plex-token", ServerType.SEERR)
        repo.saveSession("connect.sid=abc")

        val raw = store.data.first()
        assertTrue(raw[UserPreferencesRepository.KEY_API_KEY]!!.startsWith("fake:"))
        assertTrue(raw[UserPreferencesRepository.KEY_PLEX_TOKEN]!!.startsWith("fake:"))
        assertTrue(raw[UserPreferencesRepository.KEY_SESSION]!!.startsWith("fake:"))
        assertFalse(raw[UserPreferencesRepository.KEY_API_KEY]!!.contains("my-api-key"))

        val config = repo.getServerConfigOnce()
        assertEquals("my-api-key", config.apiKey)
        assertEquals("plex-token", config.plexToken)
        assertEquals("connect.sid=abc", repo.getSessionOnce())

        // Simulate legacy v1.2 plaintext entries without encryption prefix
        store.edit { prefs ->
            prefs[UserPreferencesRepository.KEY_API_KEY] = "plain-key"
            prefs[UserPreferencesRepository.KEY_PLEX_TOKEN] = "plain-plex"
            prefs[UserPreferencesRepository.KEY_SESSION] = "plain-session"
        }
        val migrated = repo.getServerConfigOnce()
        assertEquals("plain-key", migrated.apiKey)
        assertEquals("plain-plex", migrated.plexToken)
        assertEquals("plain-session", repo.getSessionOnce())
    }

    @Test
    fun `supports adding switching and deleting multiple server profiles`() = runTest {
        val store = InMemoryPreferencesDataStore()
        val repo = UserPreferencesRepository(store, FakeCipher())

        repo.saveServerConfig(
            serverUrl = "http://home.local:5055",
            apiKey = "home-key",
            plexToken = null,
            serverType = ServerType.SEERR,
            fallbackUrl = "https://home.example.com",
            profileName = "Home",
            asNewProfile = false
        )
        repo.saveServerConfig(
            serverUrl = "http://office.local:3579",
            apiKey = "office-key",
            plexToken = null,
            serverType = ServerType.OMBI,
            profileName = "Office",
            asNewProfile = true
        )

        val profiles = repo.serverProfilesFlow.first()
        assertEquals(2, profiles.size)
        val home = profiles.first { it.name == "Home" }
        val office = profiles.first { it.name == "Office" }
        assertEquals(office.id, repo.getServerConfigOnce().id)

        repo.switchProfile(home.id)
        val activeHome = repo.getServerConfigOnce()
        assertEquals("http://home.local:5055", activeHome.serverUrl)
        assertEquals("https://home.example.com", activeHome.fallbackUrl)
        assertEquals("home-key", activeHome.apiKey)

        repo.deleteProfile(home.id)
        val afterDelete = repo.serverProfilesFlow.first()
        assertEquals(1, afterDelete.size)
        assertEquals(office.id, repo.getServerConfigOnce().id)
    }

    @Test
    fun `persists fallback URL on active profile`() = runTest {
        val store = InMemoryPreferencesDataStore()
        val repo = UserPreferencesRepository(store, FakeCipher())

        repo.saveServerConfig("http://192.168.1.5:5055", "key", null, ServerType.SEERR)
        repo.saveFallbackUrl(" https://seerr.example.com ")

        assertEquals("https://seerr.example.com", repo.getServerConfigOnce().fallbackUrl)
        assertEquals("https://seerr.example.com", repo.serverProfilesFlow.first().single().fallbackUrl)
    }

    @Test
    fun `recent searches deduplicate case-insensitively and cap at 8`() = runTest {
        val store = InMemoryPreferencesDataStore()
        val repo = UserPreferencesRepository(store, FakeCipher())

        (1..10).forEach { repo.addRecentSearch("Query $it") }
        val initial = repo.recentSearchesFlow.first()
        assertEquals(8, initial.size)
        assertEquals("Query 10", initial.first())
        assertEquals("Query 3", initial.last())

        repo.addRecentSearch("query 5")
        val reordered = repo.recentSearchesFlow.first()
        assertEquals(8, reordered.size)
        assertEquals("query 5", reordered.first())
        assertEquals(1, reordered.count { it.equals("query 5", ignoreCase = true) })

        repo.clearRecentSearches()
        assertTrue(repo.recentSearchesFlow.first().isEmpty())
    }

    @Test
    fun `widget snapshot round-trips through DataStore`() = runTest {
        val store = InMemoryPreferencesDataStore()
        val repo = UserPreferencesRepository(store, FakeCipher())

        val snapshot = WidgetSnapshot(
            isConfigured = true,
            canManage = true,
            pendingCount = 4,
            items = listOf(WidgetRequestItem(id = 7, title = "Dune", statusLabel = "Pending", isPending = true)),
            updatedAtMillis = 123456L
        )
        repo.saveWidgetSnapshot(snapshot)

        assertEquals(snapshot, repo.getWidgetSnapshotOnce())
        assertEquals(snapshot, repo.widgetSnapshotFlow.first())
    }
}
