package com.example.smart_campus.ui.theme.screen_user

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smart_campus.model.normalizeAccountEmail
import com.example.smart_campus.ui.theme.*

@Composable
fun LoginScreen(
    onLoginClick: (email: String, password: String) -> Unit,
    isLoading: Boolean = false,
    allowedEmailDomains: List<String> = emptyList(),
    errorMessage: String? = null,
    onClearError: () -> Unit = {},
    serverAddress: String = "",
    onConnect: (suspend (String) -> Boolean)? = null
) {
    var email by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var passwordError by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val submit = {
        if (!isLoading) {
            emailError = normalizeAccountEmail(email) == null
            passwordError = password.isBlank() || password.length < 6
            if (!emailError && !passwordError) {
                focus.clearFocus()
                passwordVisible = false
                onLoginClick(email, password)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBgGray)
            .navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Cụm Header Gradient + Card Log In đè lên mép cong dưới
        Box(
            modifier = Modifier.fillMaxWidth()
        ) {
            //Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(TealGradientStart, TealGradientEnd)
                        )
                    )
                    .padding(top = 56.dp, start = 24.dp, end = 24.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalance,
                        contentDescription = "Campus Logo",
                        tint = Color.White,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "CAMPUS FACILITY\nBOOKING",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 28.sp,
                        letterSpacing = 0.8.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            //Card_Login
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 215.dp, start = 20.dp, end = 20.dp),
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 24.dp)
                ) {
                    Text(
                        text = "Log In",
                        color = TextNavyDark,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    //Email
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; emailError = false; onClearError() },
                        enabled = !isLoading,
                        isError = emailError,
                        supportingText = if (emailError) {
                            { Text("Enter a valid email address.") }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Email", fontSize = 13.sp) },
                        placeholder = {
                            Text(
                                text = "Enter your account email",
                                color = TextMuted,
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = "Email Icon",
                                tint = TextMuted
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TealAccent,
                            unfocusedBorderColor = BorderGray,
                            focusedLabelColor = TealAccent,
                            unfocusedLabelColor = TextMuted
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    //Password
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; passwordError = false; onClearError() },
                        isError = passwordError,
                        supportingText = if (passwordError) {
                            { Text(if (password.isBlank()) "Enter your password." else "Use at least 6 characters.") }
                        } else null,
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Password", fontSize = 13.sp) },
                        placeholder = {
                            Text(
                                text = "Enter your password",
                                color = TextMuted,
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Password Icon",
                                tint = TextMuted
                            )
                        },
                        trailingIcon = {
                            IconButton(enabled = !isLoading, onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) {
                                        Icons.Outlined.Visibility
                                    } else {
                                        Icons.Outlined.VisibilityOff
                                    },
                                    contentDescription = if (passwordVisible) {
                                        "Hide password"
                                    } else {
                                        "Show password"
                                    },
                                    tint = TextMuted
                                )
                            }
                        },
                        singleLine = true,
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TealAccent,
                            unfocusedBorderColor = BorderGray,
                            focusedLabelColor = TealAccent,
                            unfocusedLabelColor = TextMuted
                        )
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (errorMessage != null) {
                        Text(
                            errorMessage,
                            Modifier.fillMaxWidth().padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
                            color = MaterialTheme.colorScheme.error, fontSize = 14.sp
                        )
                    }
                    Button(
                        onClick = submit,
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NavyPrimary,
                            contentColor = Color.White
                        )
                    ) {
                        if (isLoading) {
                            // Đang gọi API đăng nhập
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "LOG IN",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        //Footer
        Text(
            text = if (allowedEmailDomains.isEmpty()) "Use your campus account email"
                else "Accepted domains: " + allowedEmailDomains.joinToString(", ") { "@$it" },
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp),
            color = TextMuted,
            fontSize = 12.sp
        )

        if (onConnect != null) {
            ServerSettings(serverAddress, enabled = !isLoading, onConnect = onConnect)
        }
        Spacer(modifier = Modifier.height(8.dp))

    }
}
