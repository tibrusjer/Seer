package com.limadd.seerr

import com.limadd.seerr.data.model.AppRelease
import com.limadd.seerr.data.repository.AppUpdater
import com.limadd.seerr.ui.state.UpdateStatus
import com.limadd.seerr.ui.viewmodel.UpdateViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeAppUpdater : AppUpdater {
        var findUpdateResult: suspend () -> AppRelease? = { null }
        var canInstall: Boolean = true
        var installAction: suspend (AppRelease, (Float?) -> Unit) -> Unit = { _, _ -> }
        var installCalls: Int = 0

        override suspend fun findUpdate(): AppRelease? = findUpdateResult()
        override fun canRequestPackageInstalls(): Boolean = canInstall
        override suspend fun install(release: AppRelease, onProgress: (Float?) -> Unit) {
            installCalls++
            installAction(release, onProgress)
        }
    }

    private val release = AppRelease(
        tagName = "v1.2",
        body = "Bug fixes",
        assets = listOf(AppRelease.Asset("Seer-1.2.apk", "https://example.com/Seer-1.2.apk"))
    )

    @Test
    fun `startup check announces newer release when not postponed`() = runTest {
        val updater = FakeAppUpdater().apply { findUpdateResult = { release } }
        val vm = UpdateViewModel(updater, getPostponedVersion = { null }, savePostponedVersion = {})

        assertEquals(UpdateStatus.Available(release), vm.uiState.value.status)
        assertTrue(vm.uiState.value.showDialog)
    }

    @Test
    fun `postponed version suppresses startup dialog and persists choice`() = runTest {
        var saved: String? = null
        val updater = FakeAppUpdater().apply { findUpdateResult = { release } }
        val vm = UpdateViewModel(
            updater,
            getPostponedVersion = { "1.2" },
            savePostponedVersion = { saved = it }
        )

        assertEquals(UpdateStatus.Available(release), vm.uiState.value.status)
        assertFalse(vm.uiState.value.showDialog)

        vm.postpone()
        assertEquals("1.2", saved)
    }

    @Test
    fun `manual check failure sets CheckFailed while startup failure stays Idle`() = runTest {
        val updater = FakeAppUpdater().apply { findUpdateResult = { throw IOException("offline") } }
        val vm = UpdateViewModel(updater, getPostponedVersion = { null }, savePostponedVersion = {})

        assertEquals(UpdateStatus.Idle, vm.uiState.value.status)

        vm.checkForUpdate()
        assertEquals(UpdateStatus.CheckFailed, vm.uiState.value.status)
    }

    @Test
    fun `missing install permission moves to PermissionNeeded and resumes once granted`() = runTest {
        val updater = FakeAppUpdater().apply {
            findUpdateResult = { release }
            canInstall = false
        }
        val vm = UpdateViewModel(updater, getPostponedVersion = { null }, savePostponedVersion = {})

        vm.install()
        assertEquals(UpdateStatus.PermissionNeeded(release), vm.uiState.value.status)
        assertEquals(0, updater.installCalls)

        updater.canInstall = true
        vm.onInstallPermissionResult()
        assertEquals(1, updater.installCalls)
        assertEquals(UpdateStatus.Available(release), vm.uiState.value.status)
    }

    @Test
    fun `reports determinate and indeterminate download progress`() = runTest {
        val observed = mutableListOf<Float?>()
        val updater = FakeAppUpdater().apply {
            findUpdateResult = { release }
            installAction = { _, onProgress ->
                onProgress(null)
                observed += null
                onProgress(0.5f)
                observed += 0.5f
            }
        }
        val vm = UpdateViewModel(updater, getPostponedVersion = { null }, savePostponedVersion = {})

        vm.install()
        assertEquals(listOf(null, 0.5f), observed)
        assertEquals(UpdateStatus.Available(release), vm.uiState.value.status)
    }

    @Test
    fun `download error sets InstallFailed`() = runTest {
        val updater = FakeAppUpdater().apply {
            findUpdateResult = { release }
            installAction = { _, _ -> throw IOException("timeout") }
        }
        val vm = UpdateViewModel(updater, getPostponedVersion = { null }, savePostponedVersion = {})

        vm.install()
        assertTrue(vm.uiState.value.status is UpdateStatus.InstallFailed)
    }

    @Test
    fun `install result failure event transitions to InstallFailed`() = runTest {
        val failures = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val updater = FakeAppUpdater().apply { findUpdateResult = { release } }
        val vm = UpdateViewModel(
            updater,
            getPostponedVersion = { null },
            savePostponedVersion = {},
            installFailures = failures
        )

        failures.emit(Unit)
        assertTrue(vm.uiState.value.status is UpdateStatus.InstallFailed)
    }
}
