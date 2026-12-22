package com.example.smart_campus.ui.admin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.User
import com.example.smart_campus.ui.AccountProfile
import com.example.smart_campus.ui.ProfileCard
import com.example.smart_campus.ui.ProfileRow
import com.example.smart_campus.ui.theme.ScreenBgGray
import java.time.Instant

@Composable
fun AdminProfileScreen(user: User, onLogout: () -> Unit, modifier: Modifier = Modifier) {
    AccountProfile(user, "Admin Profile", onLogout, modifier) {
        ProfileCard("Admin Permissions") {
            ProfileRow(Icons.Outlined.EventAvailable, "Approve or decline bookings")
            HorizontalDivider(color = ScreenBgGray)
            ProfileRow(Icons.Outlined.Business, "Add, edit, close and reopen facilities")
            HorizontalDivider(color = ScreenBgGray)
            ProfileRow(Icons.Outlined.Groups, "View all accounts")
        }
    }
}

@Preview(name = "Admin Profile", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun AdminProfilePreview() {
    MaterialTheme {
        AdminStandalonePreview(AdminTab.PROFILE) {
            AdminProfileScreen(User("4", "Admin Demo", "admin@example.test", Role.ADMIN, Instant.parse("2026-12-21T09:00:00Z")), {})
        }
    }
}
