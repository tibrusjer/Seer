package com.limadd.seerr

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.limadd.seerr.ui.screens.ServerConfigContent
import com.limadd.seerr.ui.state.ConnectionStatus
import com.limadd.seerr.ui.state.PlexAuthState
import com.limadd.seerr.ui.state.ServerConfigUiState
import com.limadd.seerr.ui.theme.SeerrTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SignInTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var signOuts = 0

    private fun show(uiState: ServerConfigUiState) = composeRule.setContent {
        SeerrTheme {
            ServerConfigContent(
                uiState = uiState,
                onUrlChange = {},
                onApiKeyChange = {},
                onTestConnection = {},
                onSave = {},
                onClear = { signOuts++ },
                isInitialSetup = !uiState.isConfigured
            )
        }
    }

    @Test
    fun plexCode_showsAllFourCharacters() {
        show(ServerConfigUiState(plexAuthState = PlexAuthState.PlexPinCreated(1, "AB12", "https://plex.tv/link")))

        composeRule.onNodeWithContentDescription("Code: A B 1 2").assertIsDisplayed()
        composeRule.onNodeWithText("Open in browser").assertIsDisplayed()
    }

    @Test
    fun signOut_asksFirst() {
        show(
            ServerConfigUiState(
                serverUrl = "http://192.168.1.100:5055",
                plexToken = "token",
                isConfigured = true,
                connectionStatus = ConnectionStatus.CONNECTED
            )
        )
        composeRule.onNodeWithText("Sign out").performClick()
        composeRule.onNodeWithText("Sign out?").assertIsDisplayed()
        assertEquals(0, signOuts)

        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Sign out?").assertDoesNotExist()
        assertEquals(0, signOuts)
    }
}
