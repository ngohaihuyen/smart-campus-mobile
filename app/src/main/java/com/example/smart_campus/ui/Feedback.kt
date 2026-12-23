package com.example.smart_campus.ui

import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smart_campus.ui.theme.*

@Composable
internal fun RetryPanel(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = TealAccent
) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = Color.White) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
            Text(
                message, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                color = TextNavyDark, fontSize = 13.sp, lineHeight = 18.sp
            )
            TextButton(onClick = onRetry) { Text("Try again", color = accent, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
internal fun CampusDialog(
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    dismissLabel: String? = "Cancel",
    confirmColor: Color = NavyPrimary,
    confirmEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = Modifier.imePadding().padding(24.dp).widthIn(max = 420.dp).fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        containerColor = Color.White,
        title = { Text(title, color = TextNavyDark, fontSize = 19.sp, fontWeight = FontWeight.Bold) },
        textContentColor = TextMuted,
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )
        },
        confirmButton = {
            Button(
                enabled = confirmEnabled, onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = confirmColor, contentColor = Color.White)
            ) { Text(confirmLabel) }
        },
        dismissButton = dismissLabel?.let { label ->
            { TextButton(onClick = onDismiss) { Text(label, color = TextNavyDark) } }
        }
    )
}
