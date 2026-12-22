package com.example.smart_campus.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.smart_campus.ui.theme.screen_user.FacilityDetailsScreen
import com.example.smart_campus.ui.theme.screen_user.LoginScreen
import com.example.smart_campus.ui.theme.screen_user.UserFacilitiesScreen
import com.example.smart_campus.ui.theme.screen_user.UserFacilityUiModel
import com.example.smart_campus.viewmodel.AvailabilityUiState
import com.example.smart_campus.viewmodel.FacilitiesUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LiveDataScreenTest {
    @get:Rule val compose = createComposeRule()
    private val room = UserFacilityUiModel("87", "Library Annex", "Study Room", 12, "North", "")

    @Test
    fun loginStartsEmptyAndOnlySubmitsEnteredValues() {
        val submissions = mutableListOf<Pair<String, String>>()
        compose.setContent {
            MaterialTheme { LoginScreen(onLoginClick = { email, password -> submissions.add(email to password) }) }
        }
        compose.onNodeWithText("Forgot Password", substring = true, ignoreCase = true).assertDoesNotExist()
        val fields = compose.onAllNodes(hasSetTextAction())
        fields.assertCountEquals(2)
        fields[0].assert(hasText(""))
        fields[1].assert(hasText(""))
        fields[0].performTextInput("user@campus.test")
        fields[1].performTextInput("typed-by-user")
        compose.onNodeWithText("LOG IN").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf("user@campus.test" to "typed-by-user"), submissions) }
    }

    @Test
    fun directoryShowsOnlySuppliedFacilitiesAndClearsResultsOnFailure() {
        val state = mutableStateOf<FacilitiesUiState>(FacilitiesUiState.Loading)
        compose.setContent {
            MaterialTheme {
                UserFacilitiesScreen(
                    userName = "Mai", uiState = state.value,
                    onCheckFreeRooms = { _, _ -> error("No date selected") },
                    onRetry = { state.value = FacilitiesUiState.Success(emptyList()) }
                )
            }
        }
        compose.onNodeWithText("Loading facilities...").assertExists()
        compose.onNodeWithText("VIEW DETAILS").assertDoesNotExist()
        compose.runOnIdle { state.value = FacilitiesUiState.Success(listOf(room)) }
        compose.onNodeWithText(room.name).assertExists()
        compose.onAllNodesWithText("VIEW DETAILS").assertCountEquals(1)
        compose.runOnIdle { state.value = FacilitiesUiState.Error("Offline") }
        compose.onNodeWithText(room.name).assertDoesNotExist()
        compose.onNodeWithText("Offline").assertExists()
        compose.onNodeWithText("Try again").performClick()
        compose.onNodeWithText("No facilities yet").assertExists()
        compose.onNodeWithText("VIEW DETAILS").assertDoesNotExist()
    }

    @Test
    fun noTimelineHoursOrBookingUntilAvailabilityIsKnown() {
        val availability = mutableStateOf<AvailabilityUiState>(AvailabilityUiState.Loading)
        compose.setContent {
            MaterialTheme {
                FacilityDetailsScreen(
                    facility = room, userName = "Mai", dayOptions = listOf(1L),
                    selectedDay = 1L, availability = availability.value
                )
            }
        }
        compose.onNodeWithText("07:00").assertDoesNotExist()
        compose.onNodeWithText("Confirm Booking").assertIsNotEnabled()
        compose.runOnIdle { availability.value = AvailabilityUiState.Error("Offline") }
        compose.onNodeWithText("Offline").assertExists()
        compose.onNodeWithText("07:00").assertDoesNotExist()
        compose.onNodeWithText("Confirm Booking").assertIsNotEnabled()
    }
}
