package com.example.smart_campus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.ui.admin.AdminColors
import com.example.smart_campus.ui.admin.CampusIconType
import com.example.smart_campus.ui.admin.CampusVectorIcon
import com.example.smart_campus.ui.theme.screen_user.DAY_MS
import com.example.smart_campus.ui.theme.screen_user.dateShortLabel

private val statusLabels = mapOf(
    "PENDING" to "Pending",
    "APPROVED" to "Approved",
    "REJECTED" to "Rejected",
    "CANCELLED" to "Cancelled"
)
private val rejectionBackground = Color(0xFFFCE8E8)
private val rejectionText = Color(0xFF991B24)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookingHistoryScreen(
    admin: Boolean,
    bookings: List<Booking>?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    detail: @Composable (Booking, () -> Unit) -> Unit
) {
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    var day by rememberSaveable { mutableStateOf<Long?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var page by rememberSaveable { mutableIntStateOf(1) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var filterOpen by remember { mutableStateOf(false) }
    var dateOpen by remember { mutableStateOf(false) }
    val history = remember(bookings) { bookings?.let(::BookingHistory) }
    val result = remember(history, admin, status, day, query, page, selectedId) {
        history?.page(admin, status, day, query, page, selectedId)
    }
    LaunchedEffect(result?.page) { result?.let { page = it.page } }
    val listState = key(status, day, query, result?.page) { rememberLazyListState() }
    BackHandler(enabled = selectedId != null) { selectedId = null }

    if (dateOpen) {
        // Material date pickers store a calendar date as midnight UTC.
        val picker = rememberDatePickerState(initialSelectedDateMillis = day?.times(DAY_MS))
        DatePickerDialog(
            onDismissRequest = { dateOpen = false },
            confirmButton = {
                TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                    day = picker.selectedDateMillis?.floorDiv(DAY_MS)
                    page = 1
                    dateOpen = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { day = null; page = 1; dateOpen = false }) { Text("Any date") }
            }
        ) { DatePicker(state = picker) }
    }

    Column(modifier.fillMaxSize().background(AdminColors.Background)) content@{
        if (result?.selected != null) {
            detail(result.selected) { selectedId = null }
            return@content
        }
        BookingHistoryHeader(
            title = "Booking History",
            subtitle = if (admin) "All accounts" else "My bookings",
            onBack = onBack,
            onRefresh = onRefresh
        )
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            if (error != null) {
                Text(error, Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onRefresh) { Text("Try again") }
                return@Column
            }
            if (result == null) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(16.dp))
                return@Column
            }
            if (selectedId != null) {
                Text("Booking no longer available.", Modifier.padding(top = 12.dp))
                TextButton(onClick = { selectedId = null }) { Text("Back to history") }
                return@Column
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; page = 1 },
                singleLine = true,
                label = { Text(if (admin) "Room, ID, purpose or requester" else "Room, ID or purpose") },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = RoundedCornerShape(12.dp)
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { filterOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(statusLabels[status] ?: "All statuses")
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = filterOpen, onDismissRequest = { filterOpen = false }) {
                        for (option in listOf(null) + statusLabels.keys) {
                            DropdownMenuItem(
                                text = { Text(statusLabels[option] ?: "All statuses") },
                                onClick = { status = option; page = 1; filterOpen = false }
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = { dateOpen = true }, modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text(day?.let(::dateShortLabel) ?: "Any date")
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(when (result.total) {
                    0 -> "No bookings found"
                    1 -> "1 booking"
                    else -> "${result.total} bookings"
                }, Modifier.weight(1f), color = AdminColors.Text, fontWeight = FontWeight.SemiBold)
                if (status != null || day != null || query.isNotEmpty()) {
                    TextButton(onClick = { status = null; day = null; query = ""; page = 1 }) { Text("Clear filters") }
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                state = listState,
                contentPadding = PaddingValues(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(result.entries, key = { it.bookingId }) { entry ->
                    BookingHistoryCard(entry, admin, onDetails = { selectedId = entry.bookingId })
                }
            }
            if (result.pageCount > 1) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { page = result.page - 1 }, enabled = result.page > 1) { Text("Previous") }
                    Text("${result.page} / ${result.pageCount}")
                    TextButton(onClick = { page = result.page + 1 }, enabled = result.page < result.pageCount) {
                        Text("Next")
                    }
                }
            }
        }
    }
}

@Composable
internal fun BookingHistoryHeader(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    onRefresh: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().background(AdminColors.Teal).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            subtitle?.let { Text(it, color = Color.White, style = MaterialTheme.typography.bodySmall) }
        }
        if (onRefresh != null) {
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = Color.White)
            }
        }
    }
}

@Composable
private fun BookingHistoryCard(booking: Booking, admin: Boolean, onDetails: () -> Unit) {
    val schedule = remember(booking.startTime, booking.endTime) { booking.schedule() }
    BookingCard {
        BookingTitle(booking)
        BookingLine(CampusIconType.CALENDAR, "#${booking.bookingId} · ${schedule.date}")
        BookingLine(CampusIconType.CLOCK, schedule.time)
        if (admin) BookingLine(CampusIconType.PERSON, "Booked by: ${booking.userFullName ?: booking.userId}")
        BookingLine(CampusIconType.PENCIL, "Purpose: ${booking.reason}")
        HorizontalDivider(color = AdminColors.Line)
        TextButton(
            onClick = onDetails,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = AdminColors.Blue)
        ) {
            Text("View details", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            CampusVectorIcon(CampusIconType.CHEVRON, AdminColors.Blue, Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun BookingHistoryDetails(
    booking: Booking,
    actions: @Composable () -> Unit
) {
    val schedule = remember(booking.startTime, booking.endTime) { booking.schedule() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            BookingCard {
                BookingTitle(booking)
                BookingDetailRow("Booking ID", booking.bookingId)
                BookingDetailRow("Date", schedule.date)
                BookingDetailRow("Time", schedule.time)
                BookingDetailRow("Purpose", booking.reason)
            }
        }
        val events = booking.historyEvents()
        if (events.isNotEmpty()) item {
            BookingCard {
                Text("Booking activity", color = AdminColors.Text, fontWeight = FontWeight.Bold)
                events.forEach { (label, time) -> BookingDetailRow(label, time) }
            }
        }
        booking.rejectionReason?.takeIf { booking.status == "REJECTED" && it.isNotBlank() }?.let { reason ->
            item {
                Surface(color = rejectionBackground, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Rejection reason", color = rejectionText, fontWeight = FontWeight.Bold)
                        Text(reason, color = AdminColors.Text)
                    }
                }
            }
        }
        item { actions() }
    }
}

@Composable
private fun BookingCard(content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White, contentColor = AdminColors.Text),
        border = BorderStroke(1.dp, AdminColors.Line)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@Composable
private fun BookingTitle(booking: Booking) {
    val (background, foreground) = when (booking.status) {
        "PENDING" -> Color(0xFFFFEAC0) to Color(0xFF7F4500)
        "APPROVED" -> Color(0xFFDDF3E5) to Color(0xFF17623C)
        "REJECTED" -> rejectionBackground to rejectionText
        else -> AdminColors.Line to AdminColors.Text
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            booking.facilityName ?: "Room #${booking.facilityId}",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Surface(color = background, contentColor = foreground, shape = CircleShape) {
            Text(
                statusLabels[booking.status] ?: booking.status,
                Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun BookingLine(icon: CampusIconType, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CampusVectorIcon(icon, AdminColors.Muted, Modifier.size(16.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun BookingDetailRow(label: String, value: String) {
    HorizontalDivider(color = AdminColors.Line)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(0.4f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(value, Modifier.weight(0.6f), style = MaterialTheme.typography.bodyMedium)
    }
}
