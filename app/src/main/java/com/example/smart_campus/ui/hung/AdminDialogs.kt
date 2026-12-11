package com.example.smart_campus.ui.hung

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Component dùng chung: không chứa UI của màn hình khác. */
@Composable
fun AdminApproveDialog(onDismiss: () -> Unit, onConfirm: () -> Unit, bookingId: String) {
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("Approve booking?") },
        text = { Text("Confirm approval for booking $bookingId? This will change DEMO status only.") },
        confirmButton = { Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Blue)) { Text("Approve") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(18.dp))
}

@Composable
fun AdminRejectDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("Decline booking") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("A rejection reason is required.")
            OutlinedTextField(value = reason, onValueChange = { reason = it },
                label = { Text("Reason for rejection") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
        } },
        confirmButton = { Button(enabled = reason.trim().isNotEmpty(), onClick = { onConfirm(reason.trim()) },
            colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Red)) { Text("Decline") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        shape = RoundedCornerShape(18.dp))
}

@Composable
fun AdminSaveFacilityDialog(isEditing: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Save changes?" else "Add new facility?") },
        text = { Text("Confirm saving this facility in the demo list? No backend request will be sent.") },
        confirmButton = { Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Blue)) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
fun AdminInfoDialog(title: String, message: String, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } })
}

@Preview(name = "Approval confirmation", showBackground = true)
@Composable private fun ApprovePreview() { MaterialTheme { AdminApproveDialog({}, {}, "BK-0148") } }

@Preview(name = "Reject reason", showBackground = true)
@Composable private fun RejectPreview() { MaterialTheme { AdminRejectDialog({}, {}) } }
