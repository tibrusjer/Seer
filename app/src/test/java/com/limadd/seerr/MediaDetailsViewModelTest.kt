package com.limadd.seerr

import com.limadd.seerr.data.model.Availability
import com.limadd.seerr.data.model.MediaDetails
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.MediaRequestCreateResponse
import com.limadd.seerr.data.model.PublicSettings
import com.limadd.seerr.data.model.Season
import com.limadd.seerr.data.model.SeasonStatus
import com.limadd.seerr.data.model.User
import com.limadd.seerr.ui.viewmodel.MediaDetailsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MediaDetailsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var repository: FakeSeerrRepository
    private lateinit var viewModel: MediaDetailsViewModel
    private val state get() = viewModel.uiState.value

    @Before
    fun setUp() {
        repository = FakeSeerrRepository()
        viewModel = MediaDetailsViewModel(repository)
    }

    private fun openMovie(mediaInfo: MediaInfo? = null) {
        repository.getMovieDetailsResult =
            Result.success(MediaDetails(id = 10, title = "Oppenheimer", mediaInfo = mediaInfo))
        viewModel.loadMediaDetails(mediaId = 10, mediaType = "movie")
    }

    private fun showDetails(mediaInfo: MediaInfo?, seasons: IntRange) = MediaDetails(
        id = 20,
        name = "The Last of Us",
        seasons = seasons.map { Season(id = it, seasonNumber = it, name = "Season $it", episodeCount = 8) },
        mediaInfo = mediaInfo
    )

    private fun openShow(mediaInfo: MediaInfo? = null, seasons: IntRange = 1..3) {
        repository.getTvDetailsResult = Result.success(showDetails(mediaInfo, seasons))
        viewModel.loadMediaDetails(mediaId = 20, mediaType = "tv")
    }

    @Test
    fun loadMediaDetails_forMovie_fetchesMovieDetails() = runTest {
        openMovie()

        assertFalse(state.isLoadingDetails)
        assertEquals("movie", state.mediaType)
        assertEquals(10, state.mediaId)
        assertEquals("Oppenheimer", state.mediaDetails?.displayTitle)
        assertNull(state.detailsError)
        assertTrue(state.canSubmit)
    }

    @Test
    fun loadMediaDetails_forTv_fetchesTvDetails() = runTest {
        openShow()

        assertEquals("tv", state.mediaType)
        assertEquals(20, state.mediaId)
        assertEquals(3, state.seasonOptions.size)
        assertTrue("nothing is chosen for the user", state.selectedSeasons.isEmpty())
        assertFalse(state.canSubmit)
    }

    @Test
    fun movieAvailability_decidesWhetherItCanBeRequested() = runTest {
        val cases = mapOf(
            MediaInfo(status = 1) to Availability.REQUESTABLE, // e.g. after a declined request
            MediaInfo(status = 7) to Availability.REQUESTABLE, // deleted
            MediaInfo(status = 2) to Availability.PENDING,
            MediaInfo(status = 3) to Availability.PROCESSING,
            MediaInfo(status = 5) to Availability.AVAILABLE,
            MediaInfo(status = 6) to Availability.BLOCKLISTED,
            MediaInfo(status = 1, requests = listOf(MediaRequest(id = 1, status = 3))) to Availability.REQUESTABLE,
            MediaInfo(status = 1, requests = listOf(MediaRequest(id = 1, status = 1))) to Availability.PENDING
        )
        cases.forEach { (mediaInfo, expected) ->
            openMovie(mediaInfo)
            assertEquals("$mediaInfo", expected, state.availability)
            assertEquals("$mediaInfo", expected == Availability.REQUESTABLE, state.canSubmit)
        }
    }

    @Test
    fun seasons_thatAreOwnedOrRequested_areLocked() = runTest {
        openShow(
            mediaInfo = MediaInfo(
                status = 4,
                seasons = listOf(SeasonStatus(seasonNumber = 1, status = 5)),
                requests = listOf(
                    MediaRequest(id = 1, status = 1, type = "tv", seasons = listOf(SeasonStatus(seasonNumber = 2)))
                )
            ),
            seasons = 1..4
        )

        assertEquals(
            listOf(
                Availability.AVAILABLE,
                Availability.PENDING,
                Availability.REQUESTABLE,
                Availability.REQUESTABLE
            ),
            state.seasonOptions.map { it.availability }
        )

        viewModel.toggleSeasonSelection(1)
        viewModel.toggleSeasonSelection(2)
        assertTrue(state.selectedSeasons.isEmpty())

        viewModel.toggleAllSeasons()
        assertEquals(setOf(3, 4), state.selectedSeasons)
        assertTrue(state.isSelectAllSeasons)

        viewModel.toggleAllSeasons()
        assertTrue(state.selectedSeasons.isEmpty())
    }

    @Test
    fun onlyRequestableSeason_isPreselected() = runTest {
        openShow(mediaInfo = MediaInfo(status = 4, seasons = listOf(SeasonStatus(seasonNumber = 1, status = 5))), seasons = 1..2)

        assertEquals(setOf(2), state.selectedSeasons)
        assertTrue(state.canSubmit)
    }

    @Test
    fun wholeShowsOnly_selectsEverythingAndLocksTheChoice() = runTest {
        repository.serverSettingsResult = Result.success(PublicSettings(partialRequestsEnabled = false))
        openShow()

        assertEquals(setOf(1, 2, 3), state.selectedSeasons)
        viewModel.toggleSeasonSelection(1)
        assertEquals(setOf(1, 2, 3), state.selectedSeasons)
    }

    @Test
    fun toggleSeasonSelection_togglesIndividualSeasons() = runTest {
        openShow()

        viewModel.toggleSeasonSelection(1)
        assertEquals(setOf(1), state.selectedSeasons)

        viewModel.toggleSeasonSelection(1)
        assertTrue(state.selectedSeasons.isEmpty())
    }

    @Test
    fun fourK_isOfferedOnlyWhenServerAndAccountSupportIt() = runTest {
        val enabled = Result.success(PublicSettings(movie4kEnabled = true))
        val allowed = Result.success(User(id = 1, permissions = 32 or 2048))

        repository.serverSettingsResult = enabled
        repository.currentUserResult = Result.success(User(id = 1, permissions = 32))
        openMovie()
        assertFalse(state.canRequest4k)
        viewModel.toggleIs4k()
        assertFalse(state.is4k)

        repository.serverSettingsResult = Result.success(PublicSettings())
        repository.currentUserResult = allowed
        openMovie()
        assertFalse(state.canRequest4k)

        repository.serverSettingsResult = enabled
        openMovie(MediaInfo(status = 5, status4k = 1))
        assertTrue(state.canRequest4k)
        assertFalse("the regular version is already available", state.canSubmit)
        viewModel.toggleIs4k()
        assertTrue(state.canSubmit)

        viewModel.submitRequest()
        assertEquals(true, repository.createRequestCalls.single().is4k)
    }

    @Test
    fun accountWithoutPermission_cannotRequest() = runTest {
        repository.currentUserResult = Result.success(User(id = 1, permissions = 524288)) // shows only
        openMovie()
        assertFalse(state.canSubmit)

        openShow(seasons = 1..1)
        assertTrue(state.canSubmit)
    }

    @Test
    fun submitRequest_forMovie_submitsOnce() = runTest {
        repository.createRequestResult = Result.success(MediaRequestCreateResponse(id = 555, status = 1))
        openMovie()

        viewModel.submitRequest()
        viewModel.submitRequest()

        val payload = repository.createRequestCalls.single()
        assertEquals("movie", payload.mediaType)
        assertEquals(10, payload.mediaId)
        assertNull(payload.seasons)
        assertTrue(state.requestSubmissionSuccess)
        assertFalse(state.isSubmittingRequest)
        assertEquals(555, state.createdRequest?.id)
    }

    @Test
    fun submitRequest_forTv_submitsSelectedSeasonsAndRefreshesThem() = runTest {
        openShow()
        viewModel.toggleSeasonSelection(2)
        viewModel.toggleSeasonSelection(1)
        repository.getTvDetailsResult = Result.success(
            showDetails(
                MediaInfo(
                    status = 2,
                    requests = listOf(
                        MediaRequest(id = 1, type = "tv", seasons = listOf(1, 2).map { SeasonStatus(seasonNumber = it) })
                    )
                ),
                1..3
            )
        )

        viewModel.submitRequest()

        assertEquals(listOf(1, 2), repository.createRequestCalls.single().seasons)
        assertEquals(setOf(3), state.requestableSeasons)
        assertTrue(state.selectedSeasons.isEmpty())
    }

    @Test
    fun submitRequest_handlesFailure() = runTest {
        repository.createRequestResult = Result.failure(RuntimeException("Movie Quota exceeded."))
        openMovie()

        viewModel.submitRequest()

        assertFalse(state.requestSubmissionSuccess)
        assertEquals("Movie Quota exceeded.", state.requestSubmissionError)
        assertTrue("the user can try again", state.canSubmit)
    }
}
