package com.example.smart_campus.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smart_campus.ui.theme.screen_user.facilityTypeLabel

private val roomTypes = listOf("STUDY_ROOM", "AUDITORIUM", "LAB", "LECTURE_HALL", "MEETING_ROOM", "COMPUTER_LAB", "PHYSICS_LAB")
    .associateBy(::facilityTypeLabel)

@Composable
fun AdminAddFacilityScreen(
    onBack: () -> Unit,
    onSave: (AdminFacility) -> Unit,
    modifier: Modifier = Modifier,
    initialFacility: AdminFacility? = null
) {
    var name by remember(initialFacility?.id) { mutableStateOf(initialFacility?.name.orEmpty()) }
    var type by remember(initialFacility?.id) { mutableStateOf(initialFacility?.type.orEmpty()) }
    var location by remember(initialFacility?.id) { mutableStateOf(initialFacility?.location.orEmpty()) }
    var capacity by remember(initialFacility?.id) { mutableStateOf(initialFacility?.capacity?.toString().orEmpty()) }
    var description by remember(initialFacility?.id) { mutableStateOf(initialFacility?.description.orEmpty()) }
    var active by remember(initialFacility?.id) { mutableStateOf(initialFacility?.operationalStatus != FacilityStatus.UNAVAILABLE) }
    var unavailableReason by remember(initialFacility?.id) { mutableStateOf(initialFacility?.unavailableReason ?: "MAINTENANCE") }
    var unavailableNote by remember(initialFacility?.id) { mutableStateOf(initialFacility?.unavailableNote.orEmpty()) }
    var policy by remember(initialFacility?.id) { mutableStateOf(initialFacility?.accessPolicy ?: AccessPolicy.ALL) }
    var showError by remember { mutableStateOf(false) }
    var showSaveConfirm by remember { mutableStateOf(false) }
    val capacityInt = capacity.toIntOrNull()
    val valid = name.isNotBlank() && type.isNotBlank() && location.isNotBlank() &&
        capacityInt != null && capacityInt > 0 &&
        (active || unavailableReason != "OTHER" || unavailableNote.isNotBlank())

    Column(modifier.fillMaxSize().background(AdminColors.Teal)) {
        AdminCompactHeader(
            title = if (initialFacility == null) "Add New Facility" else "Edit Facility",
            onBack = onBack
        )
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            color = Color.White
        ) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FacilityFieldLabel("Facility Name")
                    CompactInput(name, { name = it }, "e.g Physics Lab 1")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FacilityFieldLabel("Category")
                            CompactDropdown(
                                selected = facilityTypeLabel(type).ifBlank { "Select category" },
                                options = roomTypes.keys.toList(),
                                onSelect = { type = roomTypes.getValue(it) }
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FacilityFieldLabel("Capacity")
                            CompactInput(capacity, { capacity = it.filter(Char::isDigit) }, "e.g 50",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        }
                    }
                    FacilityFieldLabel("Location")
                    CompactInput(location, { location = it }, "e.g Building B, Floor 1")
                    FacilityFieldLabel("Description")
                    CompactInput(description, { description = it }, "Enter facility details, hours, instructions...",
                        height = 72.dp, singleLine = false)
                    FacilityFieldLabel("Who can book")
                    CompactDropdown(
                        selected = if (policy == AccessPolicy.ALL) "Students and teachers" else "Teachers only",
                        options = listOf("Students and teachers", "Teachers only"),
                        onSelect = { policy = if (it == "Teachers only") AccessPolicy.TEACHER_ONLY else AccessPolicy.ALL }
                    )
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        FacilityFieldLabel("Status")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (active) "Active" else "Unavailable", fontSize = 11.sp, color = AdminColors.Muted)
                            Spacer(Modifier.width(7.dp))
                            Switch(checked = active, onCheckedChange = { active = it },
                                modifier = Modifier.height(30.dp),
                                colors = SwitchDefaults.colors(checkedTrackColor = AdminColors.Blue))
                        }
                    }
                    if (!active) {
                        FacilityFieldLabel("Unavailable reason")
                        CompactDropdown(unavailableReason,
                            listOf("CLEANING", "MAINTENANCE", "OTHER"), { unavailableReason = it })
                        FacilityFieldLabel(if (unavailableReason == "OTHER") "Reason note (required)" else "Reason note")
                        CompactInput(unavailableNote, { unavailableNote = it }, "Why is this facility unavailable?")
                    }
                    if (showError && !valid) Text("Please fill in required fields and a valid capacity.",
                        color = AdminColors.Red, fontSize = 11.sp)
                }
                HorizontalDivider(color = Color(0xFFF0F2F5))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f).height(42.dp),
                        shape = RoundedCornerShape(25.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AdminColors.Text),
                        contentPadding = PaddingValues(0.dp)) { Text("Cancel", fontSize = 12.sp) }
                    Button(onClick = {
                        showError = true
                        if (valid) showSaveConfirm = true
                    }, modifier = Modifier.weight(1f).height(42.dp),
                        shape = RoundedCornerShape(25.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Blue)
                    ) { Text(if (initialFacility == null) "Save Facility" else "Save Changes", fontSize = 12.sp) }
                }
            }
        }
    }
    if (showSaveConfirm) {
        AdminSaveFacilityDialog(isEditing = initialFacility != null,
            onDismiss = { showSaveConfirm = false }, onConfirm = {
                showSaveConfirm = false
                onSave(
                    AdminFacility(
                        id = initialFacility?.id.orEmpty(),
                        name = name.trim(), type = type.trim(), location = location.trim(),
                        capacity = capacityInt ?: 0, description = description.trim(),
                        accessPolicy = policy,
                        operationalStatus = if (active) FacilityStatus.ACTIVE else FacilityStatus.UNAVAILABLE,
                        unavailableReason = if (active) null else unavailableReason,
                        unavailableNote = if (active) null else unavailableNote.trim().ifBlank { null }
                    )
                )
            })
    }

}

@Composable
private fun FacilityFieldLabel(text: String) {
    Text(text, color = Color(0xFF4E6075), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
}

@Preview(name = "Admin Add Facility · Figma + taskbar", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun AdminAddFacilityPreview() {
    MaterialTheme {
        AdminStandalonePreview(AdminTab.FACILITIES) {
            AdminAddFacilityScreen(onBack = {}, onSave = {})
        }
    }
}
