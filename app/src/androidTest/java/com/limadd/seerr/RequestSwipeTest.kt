package com.limadd.seerr

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.limadd.seerr.data.model.MediaInfo
import com.limadd.seerr.data.model.MediaRequest
import com.limadd.seerr.data.model.User
import com.limadd.seerr.ui.screens.RequestsListContent
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.HeldDecision
import com.limadd.seerr.ui.state.MainUiState
import com.limadd.seerr.ui.state.RequestDecision
import com.limadd.seerr.ui.theme.SeerrTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RequestSwipeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val movie = MediaRequest(id = 1, media = MediaInfo(title = "Dune"))
    private val approved = mutableListOf<Int>()
    private val declined = mutableListOf<Int>()
    private var state by mutableStateOf(
        MainUiState(
            connectionStatus = ConnectionStatus.CONNECTED,
            currentUser = User(id = 1, permissions = 2),
            pendingCount = 1,
            requests = listOf(movie)
        )
    )

    private fun show() = composeRule.setContent {
        SeerrTheme {
            RequestsListContent(
                uiState = state,
                onRefresh = {},
                onSelectFilter = {},
                onApprove = {
                    approved += it
                    state = state.copy(heldDecision = HeldDecision(movie, RequestDecision.APPROVE))
                },
                onDecline = {
                    declined += it
                    state = state.copy(heldDecision = HeldDecision(movie, RequestDecision.DECLINE))
                },
                onRequestClick = {},
                onClearHighlighted = {}
            )
        }
    }

    @Test
    fun undo_bringsTheCardBackWhereItWas() {
        show()
        val left = composeRule.onNodeWithText("Dune").getUnclippedBoundsInRoot().left

        composeRule.onNodeWithText("Dune").performTouchInput { swipeRight(endX = right * 6) }
        composeRule.waitForIdle()
        assertEquals(listOf(1), approved)
        assertTrue(composeRule.onAllNodesWithText("Dune").fetchSemanticsNodes().isEmpty())

        composeRule.runOnUiThread { state = state.copy(heldDecision = null) }
        composeRule.onNodeWithText("Dune").assertIsDisplayed().assertLeftPositionInRootIsEqualTo(left)
        assertEquals("the card must not decide again by itself", listOf(1), approved)

        composeRule.onNodeWithText("Dune").performTouchInput { swipeLeft(endX = -right * 6) }
        composeRule.waitForIdle()
        assertEquals(listOf(1), declined)
    }

    @Test
    fun someoneWhoCannotApprove_cannotSwipe() {
        state = state.copy(currentUser = User(id = 2, permissions = 32))
        show()

        composeRule.onNodeWithText("Pending approval").assertIsDisplayed()
        composeRule.onNodeWithText("Dune").performTouchInput { swipeRight(endX = right * 6) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Dune").assertIsDisplayed()
        assertTrue(approved.isEmpty())
    }
}
