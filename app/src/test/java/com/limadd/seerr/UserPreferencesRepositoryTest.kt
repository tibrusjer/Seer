package com.limadd.seerr

import androidx.datastore.preferences.core.edit
import com.limadd.seerr.data.local.NewServer
import com.limadd.seerr.data.local.SecretCipher
import com.limadd.seerr.data.local.UserPreferencesRepository
import com.limadd.seerr.data.local.WidgetRequestItem
import com.limadd.seerr.data.local.WidgetSnapshot
import com.limadd.seerr.data.model.CardSize
import com.limadd.seerr.data.model.ServerType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UserPreferencesRepositoryTest {

    private class FakeCipher : SecretCipher {
        private val prefix = "fake:"
        var isBroken = false
        var canEncrypt = true
        override fun encrypt(plain: String): String =
            when {
                plain.isEmpty() || plain.startsWith(prefix) -> plain
                !canEncrypt -> throw IOException("No key")
                else -> prefix + plain.reversed()
            }

        override fun decrypt(stored: String): String =
            when {
                !stored.startsWith(prefix) -> stored
                isBroken -> ""
                else -> stored.removePrefix(prefix).reversed()
            }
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

    private suspend fun UserPreferencesRepository.savedUrls() = serverProfilesFlow.first().map { it.serverUrl }

    /** What version 1.2 stored: no list of servers, and nothing encrypted. */
    private suspend fun storeFrom12() = InMemoryPreferencesDataStore().also { store ->
        store.edit { prefs ->
            prefs[UserPreferencesRepository.KEY_SERVER_URL] = "http://first:5055"
            prefs[UserPreferencesRepository.KEY_API_KEY] = "k1"
        }
    }

    @Test
    fun `adding a server after updating from 1_2 keeps the first one`() = runTest {
        val repo = UserPreferencesRepository(storeFrom12(), FakeCipher())

        repo.saveServerConfig("http://second:5055", "k2", null, ServerType.SEERR, asNewProfile = true)

        assertEquals(listOf("http://first:5055", "http://second:5055"), repo.savedUrls())
        repo.switchProfile(repo.serverProfilesFlow.first().first().id)
        assertEquals("k1", repo.getServerConfigOnce().apiKey)
    }

    @Test
    fun `adding a server with Plex or an Ombi account keeps the others`() = runTest {
        val repo = UserPreferencesRepository(InMemoryPreferencesDataStore(), FakeCipher())
        repo.saveServerConfig("http://first:5055", "k1", null, ServerType.SEERR)

        repo.savePlexSession(
            "http://second:5055", "plex", "cookie", ServerType.SEERR, NewServer("Cabin", "https://cabin.example.com")
        )
        repo.savePasswordSession("http://third:3579", "bob", "token", NewServer())

        assertEquals(listOf("http://first:5055", "http://second:5055", "http://third:3579"), repo.savedUrls())
        val second = repo.serverProfilesFlow.first()[1]
        assertEquals("Cabin", second.name)
        assertEquals("https://cabin.example.com", second.fallbackUrl)
        assertEquals("cookie", repo.getSessionOnce(second.id))
    }

    @Test
    fun `signing in again without adding a server replaces the account`() = runTest {
        val repo = UserPreferencesRepository(InMemoryPreferencesDataStore(), FakeCipher())
        repo.saveServerConfig("http://first:5055", "k1", null, ServerType.SEERR)

        repo.savePlexSession("http://first:5055", "plex", "cookie", ServerType.SEERR)

        assertEquals(listOf("http://first:5055"), repo.savedUrls())
        assertEquals("", repo.getServerConfigOnce().apiKey)
    }

    @Test
    fun `secrets survive changes made while they can't be read`() = runTest {
        val cipher = FakeCipher()
        val repo = UserPreferencesRepository(InMemoryPreferencesDataStore(), cipher)
        repo.savePlexSession("http://first:5055", "plex", "cookie", ServerType.SEERR)
        repo.saveServerConfig("http://second:5055", "k2", null, ServerType.SEERR, asNewProfile = true)
        val (first, second) = repo.serverProfilesFlow.first()

        cipher.isBroken = true
        repo.saveFallbackUrl("https://second.example.com")
        repo.switchProfile(first.id)
        repo.saveSession("renewed")
        repo.switchProfile(second.id)
        cipher.isBroken = false

        assertEquals("k2", repo.getServerConfigOnce().apiKey)
        assertEquals("plex", repo.serverProfilesFlow.first().first { it.id == first.id }.plexToken)
        assertEquals("renewed", repo.getSessionOnce(first.id))
    }

    @Test
    fun `never stores a secret as plain text`() = runTest {
        val store = InMemoryPreferencesDataStore()
        val repo = UserPreferencesRepository(store, FakeCipher().apply { canEncrypt = false })

        val result = runCatching { repo.saveServerConfig("http://first:5055", "k1", null, ServerType.SEERR) }

        assertTrue(result.exceptionOrNull() is IOException)
        assertEquals(null, store.data.first()[UserPreferencesRepository.KEY_API_KEY])
    }

    @Test
    fun `encrypts what 1_2 stored as plain text`() = runTest {
        val store = storeFrom12()
        val repo = UserPreferencesRepository(store, FakeCipher())

        repo.encryptOldSecrets()

        assertEquals("fake:1k", store.data.first()[UserPreferencesRepository.KEY_API_KEY])
        assertEquals("k1", repo.getServerConfigOnce().apiKey)
    }

    @Test
    fun `signing out opens the next server and forgets searches and the widget`() = runTest {
        val repo = UserPreferencesRepository(InMemoryPreferencesDataStore(), FakeCipher())
        repo.saveServerConfig("http://first:5055", "k1", null, ServerType.SEERR)
        repo.saveServerConfig("http://second:5055", "k2", null, ServerType.SEERR, asNewProfile = true)
        repo.addRecentSearch("Dune")
        repo.saveWidgetSnapshot(WidgetSnapshot(isConfigured = true, pendingCount = 4))

        repo.clearConfig()

        assertEquals("k1", repo.getServerConfigOnce().apiKey)
        assertEquals(listOf("http://first:5055"), repo.savedUrls())
        assertTrue(repo.recentSearchesFlow.first().isEmpty())
        assertEquals(0, repo.getWidgetSnapshotOnce().pendingCount)

        repo.clearConfig()
        assertFalse(repo.getServerConfigOnce().isValid)
        assertTrue(repo.savedUrls().isEmpty())
    }

    @Test
    fun `remembers the card size`() = runTest {
        val repo = UserPreferencesRepository(InMemoryPreferencesDataStore(), FakeCipher())
        assertEquals(CardSize.LARGE, repo.cardSizeFlow.first())
        repo.saveCardSize(CardSize.SMALL)
        assertEquals(CardSize.SMALL, repo.cardSizeFlow.first())
    }

    @Test
    fun `wide screens fit more cards in the same proportion`() {
        assertEquals(listOf(5, 4, 3, 2), CardSize.entries.map { it.columnsFor(largeColumns = 2) })
        assertEquals(listOf(12, 10, 7, 5), CardSize.entries.map { it.columnsFor(largeColumns = 5) })
    }
}
