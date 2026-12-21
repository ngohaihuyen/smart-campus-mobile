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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.dto.PageResponse
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.admin.AdminColors
import com.example.smart_campus.ui.admin.CampusIconType
import com.example.smart_campus.ui.admin.CampusVectorIcon
import com.google.gson.JsonParseException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val statusLabels = mapOf(
    "PENDING" to "Pending",
    "APPROVED" to "Approved",
    "REJECTED" to "Rejected",
    "CANCELLED" to "Cancelled"
)
private val rejectionBackground = Color(0xFFFCE8E8)
private val rejectionText = Color(0xFF991B24)

@Composable
fun BookingHistoryScreen(
    admin: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var status by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(1) }
    var refresh by remember { mutableIntStateOf(0) }
    var filterOpen by remember { mutableStateOf(false) }
    var selectedBooking by remember(admin) { mutableStateOf<Booking?>(null) }
    val listState = key(status, page, refresh) { rememberLazyListState() }
    var data by remember(admin, status, page, refresh) {
        mutableStateOf<PageResponse<Booking>?>(null)
    }
    var error by remember(admin, status, page, refresh) { mutableStateOf<String?>(null) }

    LaunchedEffect(admin, status, page, refresh) {
        try {
            val api = RetrofitClient.apiService
            val response = if (admin) api.getAllBookings(status = status, page = page)
            else api.getMyBookings(status = status, page = page)
            val body = response.body()
            if (response.isSuccessful && body?.data != null) {
                data = body.data
            } else {
                error = when {
                    response.isSuccessful -> "The server returned invalid booking history data."
                    response.code() == 401 -> "Your session has expired. Please sign in again."
                    response.code() == 403 -> "You don't have permission to view this booking history."
                    else -> "Couldn't load booking history (HTTP ${response.code()})."
                }
            }
        } catch (_: IOException) {
            error = "Couldn't reach the server. Check your connection and try again."
        } catch (_: JsonParseException) {
            error = "The server returned invalid booking history data."
        }
    }

    val booking = selectedBooking
    BackHandler(enabled = booking != null) { selectedBooking = null }

    Column(modifier.fillMaxSize().background(AdminColors.Background)) {
        if (booking != null) {
            BookingHistoryHeader("Booking Details", onBack = { selectedBooking = null })
            BookingHistoryDetails(booking, admin)
            return@Column
        }
        BookingHistoryHeader(
            title = "Booking History",
            subtitle = if (admin) null else "My bookings",
            onBack = onBack,
            onRefresh = { page = 1; refresh++ }
        )
        Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                OutlinedButton(
                    onClick = { filterOpen = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AdminColors.Line),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White, contentColor = AdminColors.Text
                    )
                ) {
                    Text(statusLabels[status] ?: "All statuses", Modifier.weight(1f))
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
            val result = data
            val loadError = error
            when {
                loadError != null -> Text(loadError, color = MaterialTheme.colorScheme.error)
                result == null -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                else -> {
                    if (result.items.isEmpty()) Text("No bookings found.")
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        state = listState,
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(result.items, key = { it.bookingId }) { entry ->
                            BookingHistoryCard(entry, admin, onDetails = { selectedBooking = entry })
                        }
                    }
                    if (page > 1 || result.total > result.limit) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { page-- }, enabled = page > 1) { Text("Previous") }
                            TextButton(
                                onClick = { page++ },
                                enabled = result.page.toLong() * result.limit < result.total
                            ) { Text("Next") }
                        }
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
        BookingLine(CampusIconType.CALENDAR, schedule.date)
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
    admin: Boolean,
    actions: (@Composable () -> Unit)? = null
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
                if (admin) BookingDetailRow("Booked by", booking.userFullName ?: booking.userId)
                BookingDetailRow("Purpose", booking.reason)
            }
        }
        booking.rejectionReason?.takeIf { it.isNotBlank() }?.let { reason ->
            item {
                Surface(color = rejectionBackground, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Rejection reason", color = rejectionText, fontWeight = FontWeight.Bold)
                        Text(reason, color = AdminColors.Text)
                    }
                }
            }
        }
        if (actions != null) item { actions() }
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

private data class BookingSchedule(val date: String, val time: String)

private fun Booking.schedule(): BookingSchedule {
    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT)
    val start = runCatching { parser.parse(startTime) }.getOrNull()
    val end = runCatching { parser.parse(endTime) }.getOrNull()
    if (start == null || end == null) return BookingSchedule("—", "$startTime – $endTime")
    fun format(date: Date, pattern: String): String = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
        timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
    }.format(date)
    val startDate = format(start, "dd MMM yyyy")
    val endDate = format(end, "dd MMM yyyy")
    val date = if (startDate == endDate) startDate else "$startDate – $endDate"
    return BookingSchedule(date, "${format(start, "HH:mm")} – ${format(end, "HH:mm")}")
}
