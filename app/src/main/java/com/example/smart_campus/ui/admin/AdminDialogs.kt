package com.example.smart_campus.ui.admin

import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.smart_campus.ui.CampusDialog

@Composable
private fun ReviewSummary(booking: AdminBooking) {
    with(booking) {
        Text("#$id · $facility", color = AdminColors.Text, fontWeight = FontWeight.Bold)
        Text(requester)
        Text("$date · $startTime – $endTime")
    }
}

@Composable
fun AdminApproveDialog(onDismiss: () -> Unit, onConfirm: () -> Unit, booking: AdminBooking) {
    CampusDialog("Approve booking?", "Approve", onDismiss, onConfirm, confirmColor = AdminColors.Blue) {
        ReviewSummary(booking)
    }
}

@Composable
fun AdminRejectDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit, booking: AdminBooking) {
    var reason by rememberSaveable(booking.id) { mutableStateOf("") }
    val trimmed = reason.trim()
    CampusDialog(
        title = "Decline booking?",
        confirmLabel = "Decline",
        onDismiss = onDismiss,
        onConfirm = { onConfirm(trimmed) },
        confirmColor = AdminColors.Red,
        confirmEnabled = trimmed.length in 1..500
    ) {
        ReviewSummary(booking)
        OutlinedTextField(
            value = reason, onValueChange = { reason = it },
            label = { Text("Reason for rejection") },
            modifier = Modifier.fillMaxWidth().height(104.dp),
            isError = trimmed.length > 500
        )
        Text(
            text = when {
                trimmed.isEmpty() -> "Enter a reason for the requester."
                trimmed.length > 500 -> "Use up to 500 characters."
                else -> trimmed.length.toString() + " / 500"
            },
            color = if (trimmed.length > 500) MaterialTheme.colorScheme.error else AdminColors.Muted,
            fontSize = 12.sp
        )
    }
}

@Composable
fun AdminSaveFacilityDialog(
    isEditing: Boolean, name: String, active: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit
) {
    CampusDialog(
        title = if (isEditing) "Save changes?" else "Add new facility?",
        confirmLabel = "Save", onDismiss = onDismiss, onConfirm = onConfirm, confirmColor = AdminColors.Blue
    ) {
        Text(name, color = AdminColors.Text, fontWeight = FontWeight.Bold)
        Text(if (active) "This facility will be active." else "This facility will be unavailable for new bookings.")
        if (isEditing) Text("Existing bookings will be kept.")
    }
}

@Composable
fun AdminInfoDialog(title: String, message: String, onDismiss: () -> Unit) {
    CampusDialog(title, "OK", onDismiss, onDismiss, dismissLabel = null, confirmColor = AdminColors.Blue) {
        Text(message)
    }
}
