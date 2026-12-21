package com.example.smart_campus.ui.admin

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.tooling.preview.Preview
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.User
import java.time.Instant

/** Demo độc lập, KHÔNG ghi đè Login của Thắng hoặc AppNavGraph chung. */
@Composable
fun AdminLoginDemo() {
    var loggedIn by remember { mutableStateOf(false) }
    if (loggedIn) {
        AdminNavigation(
            user = User("4", "Admin Demo", "admin@example.test", Role.ADMIN, Instant.EPOCH),
            onLogout = { loggedIn = false }
        )
    } else {
        AdminLogin(onLoginDemo = { loggedIn = true })
    }
}

@Preview(name = "Login -> Admin (demo)", widthDp = 390, heightDp = 844, showBackground = true)
@Composable private fun LoginFlowPreview() { MaterialTheme { AdminLoginDemo() } }
