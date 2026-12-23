package com.example.smart_campus.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.ui.admin.AdminAddFacilityScreen
import com.example.smart_campus.ui.admin.AdminBooking
import com.example.smart_campus.ui.admin.AdminBookingScreen
import com.example.smart_campus.ui.theme.SmartCampusTheme
import com.example.smart_campus.ui.theme.screen_user.*
import com.example.smart_campus.viewmodel.AvailabilityUiState
import com.example.smart_campus.viewmodel.DayAvailability
import com.example.smart_campus.viewmodel.MyBookingsUiState
import com.example.smart_campus.viewmodel.TimeSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FeedbackScreenTest {
    @get:Rule val compose = createComposeRule()
    private val booking = AdminBooking("5", "Mai", "3", "Lab B", "25 Dec 2030", "09:00", "10:00", "Study")

    @Test fun signInValidatesBeforeSendingAndClearsServerErrorWhenEdited() {
        val error = mutableStateOf<String?>(null)
        var submissions = 0
        compose.setContent {
            SmartCampusTheme {
                LoginScreen(
                    onLoginClick = { _, _ -> submissions++; error.value = "Login failed" },
                    errorMessage = error.value, onClearError = { error.value = null }
                )
            }
        }
        compose.onNodeWithText("LOG IN").performScrollTo().performClick()
        compose.onNodeWithText("Enter a valid email address.").assertExists()
        compose.onNodeWithText("Enter your password.").assertExists()
        val fields = compose.onAllNodes(hasSetTextAction())
        fields[0].performTextInput("test@campus.test")
        fields[1].performTextInput("123")
        fields[1].performImeAction()
        compose.onNodeWithText("Use at least 6 characters.").assertExists()
        compose.runOnIdle { assertEquals(0, submissions) }
        fields[1].performTextReplacement("longer")
        fields[1].performImeAction()
        compose.onNodeWithText("Login failed").assertExists()
        fields[1].performTextClearance()
        compose.onNodeWithText("Login failed").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, submissions) }
    }

    private fun openReview(action: String, onReject: (String, String) -> Unit = { _, _ -> }) {
        compose.setContent {
            SmartCampusTheme {
                AdminBookingScreen(listOf(booking), {}, { error("Unexpected approval") }, onReject, {})
            }
        }
        compose.onNodeWithText(action).performScrollTo().performClick()
    }

    @Test fun myBookingsOpensHistoryFromBelowTheTitleAndReturns() {
        val history = mutableStateOf(false)
        compose.setContent {
            SmartCampusTheme {
                MyBookingsScreen(
                    userName = "Mai",
                    uiState = MyBookingsUiState.Success(emptyList()),
                    history = history.value,
                    onHistory = { history.value = true },
                    onBackClick = { history.value = false }
                )
            }
        }
        val title = compose.onNodeWithText("My Bookings").getUnclippedBoundsInRoot()
        val action = compose.onNodeWithText("History").assertHasClickAction()
        val button = action.getUnclippedBoundsInRoot()
        assertTrue(button.top >= title.bottom && button.left > title.left)
        action.performScrollTo().performClick()
        compose.onNodeWithText("Booking History").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("My Bookings").assertIsDisplayed()
    }

    @Test fun approvalShowsWhoWhatAndWhenAndCancelDoesNotApprove() {
        openReview("Approve")
        compose.onNodeWithText("#5 · Lab B").assertExists()
        compose.onNode(hasText("Mai") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNodeWithText("25 Dec 2030 · 09:00 – 10:00").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Approve booking?").assertDoesNotExist()
    }

    @Test fun declineRequiresAReasonAndTrimsIt() {
        val submissions = mutableListOf<Pair<String, String>>()
        openReview("Decline") { id, reason -> submissions.add(id to reason) }
        val input = compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
        val decline = compose.onNode(hasText("Decline") and hasAnyAncestor(isDialog()))
        input.performTextReplacement("   ")
        decline.assertIsNotEnabled()
        input.performTextReplacement("x".repeat(501))
        decline.assertIsNotEnabled()
        input.performTextReplacement(" Maintenance ")
        decline.performClick()
        compose.runOnIdle { assertEquals(listOf("5" to "Maintenance"), submissions) }
    }

    @Test fun cancellationRequiresConfirmationAndTargetsTheSelectedReservation() {
        val submissions = mutableListOf<String>()
        val reservation = Booking(
            bookingId = "35", userId = "2", facilityId = "7", facilityName = "Library",
            startTime = "2030-12-25T09:00:00+07:00", endTime = "2030-12-25T10:00:00+07:00",
            status = "PENDING", reason = "Study", createdAt = "", updatedAt = ""
        ).toReservation(null, 0L)
        compose.setContent {
            SmartCampusTheme {
                MyBookingsScreen("Mai", uiState = MyBookingsUiState.Success(listOf(reservation)),
                    onCancelBooking = { submissions.add(it) })
            }
        }
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Keep booking").performClick()
        compose.runOnIdle { assertEquals(0, submissions.size) }
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Cancel booking").performClick()
        compose.runOnIdle { assertEquals(listOf("35"), submissions) }
    }

    @Test fun facilityEditorExplainsWhySaveIsBlocked() {
        compose.setContent {
            SmartCampusTheme { AdminAddFacilityScreen({}, { error("Invalid facility saved") }) }
        }
        compose.onNodeWithText("Save Facility").performClick()
        compose.onNodeWithText("Enter a facility name.").assertIsDisplayed()
        compose.onNodeWithText("Add new facility?").assertDoesNotExist()
    }

    @Test fun bookingChecksPurposeAndKeepsDraftWhenConfirmationIsDismissed() {
        val submissions = mutableListOf<String>()
        val day = DayAvailability(22000L, 480, 600, 120, List(4) { SlotState.FREE },
            listOf(TimeRange(epochMsAt(22000L, 480), epochMsAt(22000L, 600))), null)
        compose.setContent {
            SmartCampusTheme {
                FacilityDetailsScreen(
                    facility = UserFacilityUiModel("2", "Lab B", "Lab", 12, "North", ""),
                    userName = "Mai", dayOptions = listOf(day.epochDay), selectedDay = day.epochDay,
                    availability = AvailabilityUiState.Ready(day), selection = TimeSelection(480, 540),
                    onConfirmBookingClick = { submissions.add(it) }
                )
            }
        }
        fun review() = compose.onNodeWithText("Confirm Booking").performScrollTo().performClick()
        review()
        compose.onNodeWithText("Enter a purpose for your booking.").assertExists()
        val field = compose.onNode(hasSetTextAction())
        field.performTextReplacement("x".repeat(501))
        review()
        compose.onNodeWithText("Use up to 500 characters.").assertExists()
        field.performTextReplacement(" Study ")
        review()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(0, submissions.size) }
        review()
        compose.onNodeWithText("Confirm").performClick()
        compose.runOnIdle { assertEquals(listOf("Study"), submissions) }
    }
}
