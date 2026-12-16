package com.example.smart_campus.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.dto.PageResponse
import com.example.smart_campus.model.network.RetrofitClient
import com.google.gson.JsonParseException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private val statusLabels = mapOf(
    "PENDING" to "Pending",
    "APPROVED" to "Approved",
    "REJECTED" to "Rejected",
    "CANCELLED" to "Cancelled"
)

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

    Column(modifier.fillMaxSize().padding(16.dp)) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("Booking History", style = MaterialTheme.typography.headlineSmall)
        Row {
            Box {
                TextButton(onClick = { filterOpen = true }) {
                    Text(statusLabels[status] ?: "All statuses")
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
            TextButton(onClick = { page = 1; refresh++ }) { Text("Refresh") }
        }

        val result = data
        val loadError = error
        when {
            loadError != null -> Text(loadError, color = MaterialTheme.colorScheme.error)
            result == null -> CircularProgressIndicator()
            else -> {
                if (result.items.isEmpty()) Text("No bookings found.")
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(result.items, key = { it.bookingId }) { booking ->
                        BookingHistoryCard(booking, admin)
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

@Composable
private fun BookingHistoryCard(booking: Booking, admin: Boolean) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(booking.facilityName ?: "Room #${booking.facilityId}",
                style = MaterialTheme.typography.titleMedium)
            Text(statusLabels[booking.status] ?: booking.status)
            Text("${campusTime(booking.startTime)} – ${campusTime(booking.endTime)}")
            if (admin) Text("Booked by: ${booking.userFullName ?: booking.userId}")
            Text("Purpose: ${booking.reason}")
            booking.rejectionReason?.takeIf { it.isNotBlank() }?.let {
                Text("Rejection reason: $it")
            }
        }
    }
}

private fun campusTime(value: String): String {
    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT)
    val date = runCatching { parser.parse(value) }.getOrNull() ?: return value
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("Asia/Ho_Chi_Minh")
    }.format(date)
}
