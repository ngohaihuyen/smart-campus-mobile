package com.example.smart_campus.ui.theme.screen_user

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.User
import com.example.smart_campus.notifications.bookingUpdatesEnabled
import com.example.smart_campus.notifications.openBookingSettings
import com.example.smart_campus.notifications.testBookingChannel
import com.example.smart_campus.ui.AccountProfile
import com.example.smart_campus.ui.ProfileCard
import com.example.smart_campus.ui.ProfileRow
import com.example.smart_campus.ui.theme.*
import java.time.Instant

@Composable
fun UserProfileScreen(
    user: User,
    bottomPadding: Dp = 0.dp,
    onBackClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {}
) {
    var showRules by rememberSaveable(user.id) { mutableStateOf(false) }
    AccountProfile(
        user = user, title = "My Profile", onLogout = onLogoutClick,
        modifier = Modifier.padding(bottom = bottomPadding), onBack = onBackClick
    ) {
        ProfileCard("Settings & Support") {
            BookingUpdateSettings()
            HorizontalDivider(color = ScreenBgGray)
            ProfileRow(Icons.Outlined.Gavel, "Campus Booking Rules") { showRules = true }
        }
    }
    if (showRules) {
        AlertDialog(
            onDismissRequest = { showRules = false },
            containerColor = Color.White,
            title = { Text("Campus Booking Rules", color = TextNavyDark) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. Choose a future time within campus hours. Requests need admin approval.", color = TextNavyDark)
                    Text("2. You can cancel pending requests and approved bookings that have not started.", color = TextNavyDark)
                    Text("3. Keep classrooms and laboratories clean after use.", color = TextNavyDark)
                }
            },
            confirmButton = {
                Button(onClick = { showRules = false }, colors = ButtonDefaults.buttonColors(containerColor = TealAccent)) {
                    Text("Got It", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun BookingUpdateSettings() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(false) }
    if (!LocalInspectionMode.current) {
        LifecycleResumeEffect(context) {
            enabled = context.bookingUpdatesEnabled()
            onPauseOrDispose { }
        }
    }
    ProfileRow(
        Icons.Outlined.NotificationsActive,
        "Booking updates",
        if (enabled) "On · Manage in Android settings" else "Off · Tap to allow notifications"
    ) { context.openBookingSettings() }
    if (enabled) {
        TextButton(onClick = {
            if (context.testBookingChannel()) {
                Toast.makeText(context, "Check your notification shade", Toast.LENGTH_SHORT).show()
            } else {
                enabled = context.bookingUpdatesEnabled()
                context.openBookingSettings()
            }
        }) { Text("Send test notification", color = TealAccent) }
    }
}

@Preview(showBackground = true, widthDp = 428, heightDp = 926)
@Composable
fun UserProfileScreenPreview() {
    MaterialTheme {
        Scaffold(bottomBar = { UserBottomNavBar(selectedIndex = 3, onTabSelected = {}) }) { innerPadding ->
            UserProfileScreen(
                user = User("1", "Nguyễn An", "student1@example.test", Role.STUDENT, Instant.parse("2026-12-21T09:00:00Z")),
                bottomPadding = innerPadding.calculateBottomPadding()
            )
        }
    }
}
