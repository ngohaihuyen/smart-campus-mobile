package com.example.smart_campus.ui.admin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.smart_campus.model.User
import com.example.smart_campus.ui.AccountProfile
import com.example.smart_campus.ui.ProfileCard
import com.example.smart_campus.ui.ProfileRow
import com.example.smart_campus.ui.theme.ScreenBgGray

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
