package com.example.smart_campus.ui.admin

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.tooling.preview.Preview

/** Demo độc lập, KHÔNG ghi đè Login của Thắng hoặc AppNavGraph chung. */
@Composable
private fun AdminLoginDemo() {
    var loggedIn by remember { mutableStateOf(false) }
    if (loggedIn) {
        AdminHomeScreen(exampleBookings(), exampleFacilities().size, {}, {})
    } else {
        AdminLogin(onLoginDemo = { loggedIn = true })
    }
}

@Preview(name = "Login -> Admin (demo)", widthDp = 390, heightDp = 844, showBackground = true)
@Composable private fun LoginFlowPreview() { MaterialTheme { AdminLoginDemo() } }
