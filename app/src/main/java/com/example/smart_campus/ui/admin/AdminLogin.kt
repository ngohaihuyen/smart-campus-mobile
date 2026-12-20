package com.example.smart_campus.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Chỉ là UI test. KHÔNG phải đăng nhập bảo mật, không gọi API/JWT. */
@Composable
fun AdminLogin(
    onLoginDemo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showError by remember { mutableStateOf(false) }
    val emailValid = email.trim().matches(Regex("^[A-Za-z0-9._%+\\-]+@usth\\.edu\\.vn$", RegexOption.IGNORE_CASE))
    val passwordValid = password == "12345678"
    val errorMessage = when {
        email.isBlank() || password.isBlank() -> "Please enter your USTH email and password."
        !emailValid -> "Use an email ending in @usth.edu.vn."
        else -> "Demo password is not correct."
    }

    Column(modifier.fillMaxSize().background(AdminColors.Background)) {
        Box(Modifier.fillMaxWidth().weight(0.43f).background(AdminColors.Teal), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CampusVectorIcon(CampusIconType.BUILDING, Color.White, Modifier.size(45.dp))
                Text("CAMPUS FACILITY\nBOOKING", fontWeight = FontWeight.Bold,
                    color = Color.White, fontSize = 20.sp, lineHeight = 23.sp)
            }
        }
        Column(Modifier.fillMaxWidth().weight(0.57f).padding(horizontal = 24.dp).offset(y = (-18).dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Card(shape = RoundedCornerShape(19.dp), colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Text("Log In", fontSize = 20.sp, color = AdminColors.Text, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = email, onValueChange = { email = it; showError = false },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Email") }, placeholder = { Text("name@usth.edu.vn") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(9.dp))
                    OutlinedTextField(value = password, onValueChange = { password = it; showError = false },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Password") },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { Text(if (showPassword) "Hide" else "Show", color = AdminColors.Blue,
                            fontSize = 12.sp, modifier = Modifier.clickable { showPassword = !showPassword }.padding(8.dp)) },
                        shape = RoundedCornerShape(9.dp))
                    Text("Forgot Password?", modifier = Modifier.align(Alignment.End),
                        fontSize = 11.sp, color = AdminColors.Blue)
                    if (showError) Text(errorMessage, color = AdminColors.Red, fontSize = 12.sp)
                    Button(onClick = { if (emailValid && passwordValid) onLoginDemo(email.trim()) else showError = true },
                        modifier = Modifier.fillMaxWidth().height(45.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Text)) {
                        Text("LOG IN", fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("For UI demonstration only", color = AdminColors.Muted, fontSize = 11.sp)
        }
    }
}

@Preview(name = "Admin - Login UI", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun AdminLoginPreview() { MaterialTheme { AdminLogin(onLoginDemo = {}) } }
