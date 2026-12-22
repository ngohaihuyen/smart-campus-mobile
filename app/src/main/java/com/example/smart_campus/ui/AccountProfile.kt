package com.example.smart_campus.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smart_campus.model.User
import com.example.smart_campus.ui.theme.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val memberDate = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
    .withZone(ZoneId.of("Asia/Ho_Chi_Minh"))

internal fun formatMemberSince(createdAt: Instant): String = memberDate.format(createdAt)

@Composable
internal fun AccountProfile(
    user: User,
    title: String,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Box(modifier.fillMaxSize().background(TealGradientStart).statusBarsPadding()) {
        Box(Modifier.fillMaxSize().background(ScreenBgGray).verticalScroll(rememberScrollState())) {
            Box(
                Modifier.fillMaxWidth().height(150.dp).background(
                    Brush.verticalGradient(listOf(TealGradientStart, TealGradientEnd)),
                    RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                )
            )
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
                    if (onBack != null) {
                        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                        }
                    }
                    Text(
                        title, Modifier.padding(horizontal = 48.dp).semantics { heading() },
                        color = Color.White, fontWeight = FontWeight.Bold,
                        fontSize = 19.sp, textAlign = TextAlign.Center
                    )
                }
                ProfileCard {
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.Person, null, tint = TealGradientStart,
                            modifier = Modifier.size(56.dp).background(TealAccent.copy(alpha = 0.11f), CircleShape).padding(10.dp)
                        )
                        Text(
                            user.fullName, Modifier.padding(top = 8.dp), color = TextNavyDark,
                            fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center
                        )
                        Text(user.email, color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
                        Surface(Modifier.padding(top = 8.dp), shape = CircleShape, color = TealAccent.copy(alpha = 0.10f)) {
                            Text(
                                user.role.name, Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                color = TealGradientStart, fontSize = 11.sp, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                ProfileCard("Account Information") {
                    ProfileRow(Icons.Outlined.Badge, "Account ID", user.id)
                    HorizontalDivider(color = ScreenBgGray)
                    ProfileRow(Icons.Outlined.DateRange, "Member since", formatMemberSince(user.createdAt))
                }
                content()
                LogoutButton(user.id, onLogout)
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
internal fun ProfileCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
        color = Color.White, shape = RoundedCornerShape(20.dp), shadowElevation = 3.dp
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            if (title != null) {
                Text(
                    title, Modifier.padding(bottom = 4.dp).semantics { heading() },
                    fontSize = 15.sp, color = TextNavyDark, fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}

@Composable
internal fun ProfileRow(
    icon: ImageVector,
    title: String,
    detail: String? = null,
    onClick: (() -> Unit)? = null
) {
    val action = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Row(
        Modifier.fillMaxWidth().then(action).heightIn(min = 48.dp).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            icon, null, tint = TealAccent, modifier = Modifier.size(34.dp)
                .background(TealAccent.copy(alpha = 0.09f), RoundedCornerShape(10.dp)).padding(7.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextNavyDark)
            if (detail != null) Text(detail, fontSize = 13.sp, color = TextMuted)
        }
        if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = TextMuted)
    }
}

@Composable
private fun LogoutButton(userId: String, onLogout: () -> Unit) {
    var confirming by rememberSaveable(userId) { mutableStateOf(false) }
    val red = Color(0xFFB42318)
    OutlinedButton(
        onClick = { confirming = true },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFFFFF5F4), contentColor = red),
        border = BorderStroke(1.dp, red.copy(alpha = 0.3f))
    ) {
        Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("LOG OUT", fontWeight = FontWeight.Bold)
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            containerColor = Color.White,
            title = { Text("Log out?", color = TextNavyDark) },
            text = { Text("You’ll need to sign in again to use Smart Campus on this device.", color = TextMuted) },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text("Cancel", color = TealGradientStart) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (confirming) {
                            confirming = false
                            onLogout()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = red)
                ) { Text("Log out", color = Color.White) }
            }
        )
    }
}
