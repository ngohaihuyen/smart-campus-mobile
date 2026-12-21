package com.example.smart_campus.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.User
import java.time.Instant

@Composable
fun AdminProfileScreen(user: User, onLogout: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().background(AdminColors.Background).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AdminHeader("Profile", "Administrator account")
        Card(Modifier.fillMaxWidth().padding(horizontal = 14.dp), shape = RoundedCornerShape(13.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(user.fullName, color = AdminColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(user.email, color = AdminColors.Muted, fontSize = 14.sp)
                Text(user.role.name, color = AdminColors.Teal, fontSize = 12.sp)
                HorizontalDivider(color = AdminColors.Line)
                Text("Account ID  ${user.id}", color = AdminColors.Text, fontSize = 14.sp)
                OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                    Text("LOG OUT", color = AdminColors.Red)
                }
            }
        }
    }
}

@Preview(name = "Admin Profile", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun AdminProfilePreview() {
    MaterialTheme {
        AdminStandalonePreview(AdminTab.PROFILE) {
            AdminProfileScreen(User("4", "Admin Demo", "admin@example.test", Role.ADMIN, Instant.EPOCH), {})
        }
    }
}
