package com.example.smart_campus.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.User
import com.example.smart_campus.ui.admin.AdminProfileScreen
import com.example.smart_campus.ui.theme.screen_user.UserProfileScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class ProfileScreenTest {
    @get:Rule val compose = createComposeRule()
    private val user = User("42", "Lê Mai", "mai@example.test", Role.TEACHER, Instant.parse("2026-12-21T18:00:00Z"))

    @Test
    fun userCanReviewRulesAndReturnWithoutLoggingOut() {
        var backs = 0
        compose.setContent {
            MaterialTheme {
                UserProfileScreen(user, onBackClick = { backs++ }, onLogoutClick = { error("Unexpected logout") })
            }
        }
        checkIdentity(user)
        compose.onNodeWithContentDescription("Edit Avatar").assertDoesNotExist()
        compose.onNodeWithText("Admin Permissions").assertDoesNotExist()
        compose.onNodeWithText("Booking updates").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Campus Booking Rules").performScrollTo().performClick()
        compose.onNodeWithText("Got It").performClick()
        compose.onNodeWithText("Got It").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, backs) }
    }

    @Test
    fun studentLogoutRequiresConfirmation() {
        var logouts = 0
        compose.setContent {
            MaterialTheme { UserProfileScreen(user.copy(role = Role.STUDENT), onLogoutClick = { logouts++ }) }
        }
        compose.onNodeWithText("STUDENT").assertExists()
        checkLogout { logouts }
    }

    @Test
    fun adminSeesAccountAndPermissionsAndMustConfirmLogout() {
        val admin = user.copy(id = "97", fullName = "Minh Trần", email = "minh@example.test", role = Role.ADMIN)
        var logouts = 0
        compose.setContent {
            MaterialTheme { AdminProfileScreen(admin, onLogout = { logouts++ }) }
        }
        checkIdentity(admin)
        compose.onNodeWithText("Booking updates").assertDoesNotExist()
        compose.onNodeWithText("Approve or decline bookings").assertExists()
        compose.onNodeWithText("Add, edit, close and reopen facilities").assertExists()
        compose.onNodeWithText("View all accounts").performScrollTo().assertIsDisplayed()
        checkLogout { logouts }
    }

    private fun checkIdentity(account: User) {
        listOf(account.fullName, account.email, account.role.name, account.id, "22 Dec 2026").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
    }

    private fun checkLogout(count: () -> Int) {
        compose.onNodeWithText("LOG OUT").performScrollTo().performClick()
        compose.onNodeWithText("Log out?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Log out?").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, count()) }
        compose.onNodeWithText("LOG OUT").performScrollTo().performClick()
        compose.onNodeWithText("Log out").performClick()
        compose.runOnIdle { assertEquals(1, count()) }
    }
}
