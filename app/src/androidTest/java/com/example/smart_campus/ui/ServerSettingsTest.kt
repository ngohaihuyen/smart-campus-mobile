package com.example.smart_campus.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.smart_campus.ui.theme.SmartCampusTheme
import com.example.smart_campus.ui.theme.screen_user.LoginScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ServerSettingsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun validatesAddressAndOffersEmulatorAfterFailedConnection() {
        val attempts = mutableListOf<String>()
        compose.setContent {
            SmartCampusTheme {
                LoginScreen(
                    onLoginClick = { _, _ -> error("Should not submit credentials") },
                    serverAddress = "192.168.1.5:3000",
                    onConnect = { attempts.add(it); it == "10.0.2.2:3000" }
                )
            }
        }
        compose.onNodeWithText("Server · 192.168.1.5:3000").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Server · 192.168.1.5:3000").performScrollTo().performClick()
        val input = compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
        input.performTextReplacement("192.168.1.999")
        compose.onNodeWithText("Test & save").performClick()
        compose.onNodeWithText("Enter a local IPv4", substring = true).assertExists()
        input.performTextReplacement("192.168.1.6")
        compose.onNodeWithText("Test & save").performClick()
        compose.onNodeWithText("Cannot reach Smart Campus", substring = true).assertExists()
        compose.onNodeWithText("Use Android Emulator").performScrollTo().performClick()
        compose.onNodeWithText("Test & save").performClick()
        compose.onNodeWithText("Server settings").assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf("192.168.1.6", "10.0.2.2:3000"), attempts) }
    }
}
