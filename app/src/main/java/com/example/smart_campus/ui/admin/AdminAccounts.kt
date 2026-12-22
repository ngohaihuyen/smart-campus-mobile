package com.example.smart_campus.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.smart_campus.data.repository.AdminRepository
import com.example.smart_campus.data.repository.ApiException
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.dto.PageResponse
import com.example.smart_campus.model.dto.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private val roles = listOf(null, Role.STUDENT, Role.TEACHER, Role.ADMIN)
private fun Role?.label() = this?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "All"

@Composable
internal fun AdminAccountsScreen(repository: AdminRepository, adminId: String, onBack: () -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf<Role?>(null) }
    var page by rememberSaveable { mutableIntStateOf(1) }
    var refresh by remember { mutableIntStateOf(0) }
    val query = search.trim()
    var result by remember(query, role, page, refresh) { mutableStateOf<PageResponse<User>?>(null) }
    var error by remember(query, role, page, refresh) { mutableStateOf<String?>(null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(repository, lifecycle, query, role, page, refresh) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                if (query.isNotEmpty()) delay(300)
                val response = repository.accounts(query, role, page)
                if (page > 1 && response.items.isEmpty()) page = 1
                else result = response
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                result = null
                error = if (e is ApiException) e.message else "Could not load accounts. Please try again."
            }
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        Box(Modifier.background(AdminColors.Teal)) { AdminCompactHeader("Accounts", onBack) }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(14.dp)
        ) {
            item(key = "filters") {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it.take(254); page = 1 },
                    singleLine = true,
                    label = { Text("Search name, email or ID", fontSize = 13.sp) },
                    leadingIcon = { CampusVectorIcon(CampusIconType.SEARCH, AdminColors.Teal, Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (search.isNotEmpty()) IconButton(onClick = { search = ""; page = 1 }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    roles.forEach { option ->
                        FilterChip(
                            selected = option == role,
                            onClick = { role = option; page = 1 },
                            label = { Text(option.label(), fontSize = 12.sp) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AdminColors.Blue, selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
            val accounts = result
            val message = error
            when {
                message != null -> item {
                    Text(message, color = AdminColors.Text)
                    TextButton(onClick = { refresh++ }) { Text("Retry") }
                }
                accounts == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = AdminColors.Teal) }
                else -> {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (accounts.total == 1) "1 account" else "${accounts.total} accounts",
                                modifier = Modifier.weight(1f), color = AdminColors.Text, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { refresh++ }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh accounts", tint = AdminColors.Teal)
                            }
                        }
                    }
                    if (accounts.items.isEmpty()) item {
                        Text("No matching accounts", color = AdminColors.Text)
                        if (query.isNotEmpty() || role != null) TextButton(onClick = { search = ""; role = null; page = 1 }) {
                            Text("Clear filters")
                        }
                    }
                    items(accounts.items, key = { it.userId }) { AccountCard(it, it.userId == adminId) }
                    if (accounts.total > accounts.limit) item {
                        val pages = (accounts.total - 1) / accounts.limit + 1
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            TextButton(enabled = page > 1, onClick = { page-- }) { Text("Previous") }
                            Text("$page / $pages", color = AdminColors.Text)
                            TextButton(enabled = page < pages, onClick = { page++ }) { Text("Next") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountCard(user: User, isMe: Boolean) {
    val role = Role.from(user.role)
    val tint = when (role) {
        Role.ADMIN -> AdminColors.Blue
        Role.TEACHER -> AdminColors.Teal
        else -> AdminColors.TealDeep
    }
    Surface(shape = RoundedCornerShape(12.dp), color = Color.White) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(36.dp).background(tint.copy(alpha = .09f), CircleShape), contentAlignment = Alignment.Center) {
                Text(user.fullName.trim().take(1).uppercase(), color = tint, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(user.fullName, Modifier.weight(1f), color = AdminColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(role.label(), Modifier.background(tint.copy(alpha = .09f), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 3.dp), color = tint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(user.email, color = AdminColors.Text, fontSize = 13.sp)
                Text("ID #${user.userId}" + if (isMe) "  ·  You" else "", color = AdminColors.TealDeep, fontSize = 12.sp)
            }
        }
    }
}
