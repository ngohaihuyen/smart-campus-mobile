package com.example.smart_campus.ui.theme.screen_user

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smart_campus.model.network.EMULATOR_SERVER
import com.example.smart_campus.model.network.campusUrl
import com.example.smart_campus.ui.CampusDialog
import com.example.smart_campus.ui.theme.TealAccent
import kotlinx.coroutines.launch

@Composable
internal fun ServerSettings(address: String, enabled: Boolean, onConnect: suspend (String) -> Boolean) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = true }, enabled = enabled, colors = ButtonDefaults.textButtonColors(contentColor = TealAccent)) {
        Icon(Icons.Outlined.Dns, contentDescription = null, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text("Server · $address", fontSize = 13.sp)
    }
    if (!open) return

    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf(address) }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    CampusDialog(
        title = "Server settings",
        confirmLabel = if (checking) "Checking…" else "Test & save",
        confirmEnabled = enabled && !checking,
        onDismiss = { open = false },
        onConfirm = {
            if (campusUrl(input) == null) {
                error = "Enter a local IPv4 address, optionally with a port or /api."
            } else {
                checking = true
                error = null
                scope.launch {
                    if (onConnect(input)) open = false
                    else error = "Cannot reach Smart Campus. Check the IP, Wi-Fi and backend."
                    checking = false
                }
            }
        }
    ) {
        Text("Use the IP shown under “Phone on same Wi-Fi” on your backend. Only connect on a trusted network.")
        OutlinedTextField(
            value = input,
            onValueChange = { input = it; error = null },
            label = { Text("IP or API URL") },
            placeholder = { Text("192.168.1.5:3000") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            enabled = !checking,
            singleLine = true,
            isError = error != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(
            onClick = { input = EMULATOR_SERVER; error = null },
            enabled = !checking,
            contentPadding = PaddingValues(0.dp)
        ) { Text("Use Android Emulator", color = TealAccent) }
    }
}
