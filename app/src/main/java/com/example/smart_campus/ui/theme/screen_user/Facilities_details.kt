package com.example.smart_campus.ui.theme.screen_user

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smart_campus.ui.theme.*
import com.example.smart_campus.viewmodel.AvailabilityUiState
import com.example.smart_campus.viewmodel.DayAvailability
import com.example.smart_campus.viewmodel.TimeSelection

// Trạng thái các khung giờ trong ngày trên Availability Timeline
enum class TimelineSlotStatus(val color: Color, val label: String) {
    AVAILABLE(Color(0xFF12B76A), "Available"),
    OCCUPIED(Color(0xFFF04438), "Occupied"),
    PENDING(Color(0xFFF79009), "Pending"),
    MY_SELECTION(Color(0xFF2E90FA), "My Selection"),
    UNAVAILABLE(Color(0xFFD0D5DD), "Unavailable") // giờ đã qua / ngoài giờ / phòng không đặt được
}

private fun SlotState.toTimelineStatus(): TimelineSlotStatus = when (this) {
    SlotState.FREE -> TimelineSlotStatus.AVAILABLE
    SlotState.APPROVED -> TimelineSlotStatus.OCCUPIED
    SlotState.PENDING -> TimelineSlotStatus.PENDING
    SlotState.UNAVAILABLE -> TimelineSlotStatus.UNAVAILABLE
}

/** Một lựa chọn giờ trong menu: giờ đã có người đặt thì bị làm mờ, không bấm được. */
private data class TimeOption(val minute: Int, val enabled: Boolean, val note: String? = null)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FacilityDetailsScreen(
    facility: UserFacilityUiModel? = null,
    userName: String,
    // Dữ liệu đặt phòng từ FacilityDetailsViewModel (B01 availability)
    dayOptions: List<Long> = upcomingDays(System.currentTimeMillis()),
    selectedDay: Long = dayOptions.first(),
    availability: AvailabilityUiState = AvailabilityUiState.Loading,
    selection: TimeSelection? = null,
    isSubmitting: Boolean = false,
    onBackClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onSelectDay: (Long) -> Unit = {},
    onSelectStart: (Int) -> Unit = {},
    onSelectEnd: (Int) -> Unit = {},
    onRetry: () -> Unit = {},
    onConfirmBookingClick: (reason: String) -> Unit = {}
) {
    val facilityName = facility?.name ?: "Lecture Hall A21"
    val facilityLocation = facility?.location ?: "Building A21, Floor 8"
    val facilityCapacity = facility?.capacity ?: 300
    val facilityType = facility?.category ?: "Lecture Hall"
    val facilityDescription = facility?.description
        ?: "Lecture Hall A21 is one of the premier spaces, optimized for large lectures, keynotes, and hybrid classes"

    // State cho 3 tab thông tin
    val tabs = listOf("Description", "Equipment", "Rules")
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    val equipmentList = remember {
        listOf("Projector", "Whiteboard", "Wifi", "Microphone", "Podium")
    }

    // Ngày & khung giờ đang chọn (lấy từ ViewModel)
    val ready: DayAvailability? = (availability as? AvailabilityUiState.Ready)?.day
    val dateLongText = dateLongLabel(selectedDay)
    val dateShortText = dateShortLabel(selectedDay)
    val currentStartTime = selection?.let { clockLabel(it.startMinute) } ?: "--:--"
    val currentEndTime = selection?.let { clockLabel(it.endMinute) } ?: "--:--"
    val totalDurationText = selection?.let { durationLabel(it.endMinute - it.startMinute) } ?: "—"
    var reason by remember { mutableStateOf("") }
    val canConfirm = ready != null && ready.blockedReason == null && selection != null && !isSubmitting

    // State bật/tắt bảng xác nhận đặt phòng
    var showConfirmDialog by remember { mutableStateOf(false) }

    // Menu giờ bắt đầu: ô nào đã có người đặt / đã qua thì làm mờ
    val startOptions = remember(ready) {
        if (ready == null) emptyList() else slotStarts(ready.openMinutes, ready.closeMinutes)
            .mapIndexed { index, minute ->
                val state = ready.slots.getOrNull(index) ?: SlotState.UNAVAILABLE
                TimeOption(minute, enabled = state == SlotState.FREE, note = slotNote(state))
            }
    }
    // Menu giờ kết thúc: tối đa maxDurationMinutes, không vượt qua lịch đã đặt
    val endOptionList = remember(ready, selection?.startMinute) {
        val start = selection?.startMinute
        if (ready == null || start == null) emptyList() else endOptions(start, ready.closeMinutes, ready.maxDurationMinutes)
            .map { minute ->
                val ok = isEndSelectable(ready.epochDay, start, minute, ready.free)
                TimeOption(minute, enabled = ok, note = if (ok) null else "Occupied")
            }
    }

    // Thanh thời gian: trạng thái thật của từng ô 30 phút + khung đang chọn
    val timelineSegments = remember(ready, selection) {
        if (ready == null) emptyList() else slotStarts(ready.openMinutes, ready.closeMinutes)
            .mapIndexed { index, minute ->
                val selected = selection != null && minute >= selection.startMinute && minute < selection.endMinute
                if (selected) TimelineSlotStatus.MY_SELECTION
                else (ready.slots.getOrNull(index) ?: SlotState.UNAVAILABLE).toTimelineStatus()
            }
    }

    // BẢNG XÁC NHẬN ĐẶT PHÒNG (Hiện lên khi bấm nút Confirm Booking)
    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(22.dp),
            icon = {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE6F2F3)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventAvailable,
                        contentDescription = "Confirm Booking",
                        tint = TealAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            },
            title = {
                Text(
                    text = "Confirm Booking",
                    color = TextNavyDark,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Please review your reservation details before confirming:",
                        color = TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Khung tóm tắt thông tin trong bảng xác nhận
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF8FAFC))
                            .border(1.dp, Color(0xFFEAECF0), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryDetailRow(
                            label = "Facility:",
                            value = facilityName
                        )
                        SummaryDetailRow(
                            label = "Date:",
                            value = dateShortText
                        )
                        SummaryDetailRow(
                            label = "Time slot:",
                            value = "$currentStartTime – $currentEndTime"
                        )
                        SummaryDetailRow(
                            label = "Duration:",
                            value = totalDurationText,
                            valueColor = TealAccent
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onConfirmBookingClick(reason)
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NavyPrimary,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Confirm",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showConfirmDialog = false },
                    shape = CircleShape,
                    border = BorderStroke(1.dp, BorderGray),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Cancel",
                        color = TextNavyDark,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBgGray)
    ) {
        // LỚP 1: Header Gradient bo cong 2 góc dưới (Cố định)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(185.dp)
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(TealGradientStart, TealGradientEnd)
                    )
                )
        )

        // LỚP 2: Chia màn hình thành 2 vùng: Vùng trên cố định + Vùng dưới chỉ cuộn Card 2
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // --- PHẦN 1: (Top Bar + Card 1 Thông tin phòng) ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(44.dp))

                // Thanh Top Bar: Back + Tiêu đề + Pill User
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Text(
                        text = "Facilities Details",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.22f))
                            .clickable { onProfileClick() }
                            .padding(start = 6.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "User Avatar",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = userName,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // CARD 1: Ảnh bìa + Thông tin phòng + Tabs (Cố định, đè lên đáy Header)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 8.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(145.dp)
                                .background(Color(0xFFD6E6E8)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apartment,
                                contentDescription = facilityName,
                                tint = TealGradientStart.copy(alpha = 0.45f),
                                modifier = Modifier.size(50.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = facilityName,
                                color = TextNavyDark,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = "Location",
                                    tint = TextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = facilityLocation,
                                    color = TextMuted,
                                    fontSize = 12.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                InfoPillBadge(text = "Capacity: $facilityCapacity people")
                                InfoPillBadge(text = "Type: $facilityType")
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Thanh 3 Tabs: Description | Equipment | Rules
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                                ) {
                                    tabs.forEachIndexed { index, title ->
                                        val isSelected = selectedTabIndex == index
                                        Column(
                                            modifier = Modifier
                                                .width(IntrinsicSize.Max)
                                                .clickable { selectedTabIndex = index }
                                        ) {
                                            Text(
                                                text = title,
                                                color = if (isSelected) TealAccent else TextMuted,
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(2.dp)
                                                    .background(if (isSelected) TealAccent else Color.Transparent)
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(thickness = 1.dp, color = Color(0xFFEAECF0))
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            when (selectedTabIndex) {
                                0 -> {
                                    Text(
                                        text = facilityDescription,
                                        color = TextMuted,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Available Equipment",
                                        color = TextNavyDark,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        equipmentList.forEach { item ->
                                            EquipmentTagChip(label = item)
                                        }
                                    }
                                }
                                1 -> {
                                    Text(
                                        text = "All equipment is pre-installed and tested prior to scheduled sessions:",
                                        color = TextMuted,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        equipmentList.forEach { item ->
                                            EquipmentTagChip(label = item)
                                        }
                                    }
                                }
                                2 -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        RuleBulletItem("Check in within 15 minutes of your reserved start time.")
                                        RuleBulletItem("No food or open beverages allowed near audio/projector consoles.")
                                        RuleBulletItem("Turn off lights, AC, and microphones before leaving.")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // --- PHẦN 2: CARD 2 (Book This Facility) ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 24.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Book This Facility",
                            color = TextNavyDark,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )

                        // 1. Select Date (hôm nay + 6 ngày tới)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Select Date",
                                color = Color(0xFF344054),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            var dateMenuOpen by remember { mutableStateOf(false) }
                            Box {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFF8FAFC))
                                        .border(1.dp, BorderGray, RoundedCornerShape(10.dp))
                                        .clickable { dateMenuOpen = true }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CalendarToday,
                                        contentDescription = "Select Date",
                                        tint = TextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = dateLongText,
                                        color = Color(0xFF101828),
                                        fontSize = 13.sp
                                    )
                                }
                                DropdownMenu(
                                    expanded = dateMenuOpen,
                                    onDismissRequest = { dateMenuOpen = false },
                                    containerColor = Color.White
                                ) {
                                    dayOptions.forEach { day ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = dateLongLabel(day),
                                                    fontSize = 13.sp,
                                                    fontWeight = if (day == selectedDay) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (day == selectedDay) TealAccent else TextNavyDark
                                                )
                                            },
                                            onClick = {
                                                dateMenuOpen = false
                                                onSelectDay(day)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Start Time & End Time (giờ đã có người đặt bị làm mờ trong menu)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TimeSelectorField(
                                label = "Start Time",
                                timeText = currentStartTime,
                                options = startOptions,
                                selectedMinute = selection?.startMinute,
                                modifier = Modifier.weight(1f),
                                onSelect = onSelectStart
                            )
                            TimeSelectorField(
                                label = "End Time",
                                timeText = currentEndTime,
                                options = endOptionList,
                                selectedMinute = selection?.endMinute,
                                modifier = Modifier.weight(1f),
                                onSelect = onSelectEnd
                            )
                        }

                        // 3. Availability Timeline
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Availability Timeline",
                                    color = TextNavyDark,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = ready?.let { "${clockLabel(it.openMinutes)} – ${clockLabel(it.closeMinutes)}" } ?: "",
                                    color = TextMuted,
                                    fontSize = 11.sp
                                )
                            }

                            when (availability) {
                                is AvailabilityUiState.Loading -> LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(18.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    color = TealAccent,
                                    trackColor = Color(0xFFE6F2F3)
                                )

                                is AvailabilityUiState.Error -> Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = availability.message,
                                        color = Color(0xFFD92D20),
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onRetry) {
                                        Text("Try again", color = TealAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                is AvailabilityUiState.Ready -> Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(18.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    timelineSegments.forEach { slot ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .background(slot.color)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val open = ready?.openMinutes ?: DEFAULT_OPENING_MINUTES
                                val close = ready?.closeMinutes ?: DEFAULT_CLOSING_MINUTES
                                (open..close step 120).map { clockLabel(it) }
                                    .forEach { tick ->
                                        Text(
                                            text = tick,
                                            color = TextMuted,
                                            fontSize = 9.sp
                                        )
                                    }
                            }

                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TimelineSlotStatus.entries.forEach { status ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(status.color)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = status.label,
                                            color = Color(0xFF475467),
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }

                        // 4. Hộp Booking Summary
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF8FAFC))
                                .border(1.dp, Color(0xFFEAECF0), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Booking Summary",
                                color = TextNavyDark,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            SummaryDetailRow(
                                label = "Date:",
                                value = dateShortText
                            )
                            SummaryDetailRow(
                                label = "Time slot:",
                                value = "$currentStartTime – $currentEndTime"
                            )
                            SummaryDetailRow(
                                label = "Total Duration:",
                                value = totalDurationText,
                                valueColor = TealAccent
                            )
                        }

                        // 5. Mục đích sử dụng (backend bắt buộc "reason")
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { if (it.length <= 500) reason = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Purpose", fontSize = 12.sp) },
                            placeholder = { Text("VD: Họp nhóm đồ án", color = TextMuted, fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TealAccent,
                                unfocusedBorderColor = BorderGray,
                                focusedLabelColor = TealAccent,
                                unfocusedLabelColor = TextMuted
                            )
                        )

                        // Lý do không đặt được (phòng ngừng hoạt động / chỉ giảng viên / hết giờ trống)
                        val blockedNote = when {
                            ready == null -> null
                            ready.blockedReason != null -> ready.blockedReason
                            selection == null -> "Không còn khung giờ trống trong ngày này, hãy chọn ngày khác"
                            else -> null
                        }
                        if (blockedNote != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = blockedNote,
                                    color = Color(0xFFB45309),
                                    fontSize = 12.sp
                                )
                            }
                        }

                        // 6. Nút Confirm Booking -> Mở bảng xác nhận
                        Button(
                            onClick = { showConfirmDialog = true },
                            enabled = canConfirm,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NavyPrimary,
                                contentColor = Color.White
                            )
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = "Confirm Booking",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPillBadge(text: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xFFE6F2F3))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = TealAccent,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun EquipmentTagChip(label: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xFFF2F4F7))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = Color(0xFF344054),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun RuleBulletItem(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = "•",
            color = TealAccent,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(end = 6.dp)
        )
        Text(
            text = text,
            color = TextMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun TimeSelectorField(
    label: String,
    timeText: String,
    options: List<TimeOption>,
    selectedMinute: Int?,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            color = Color(0xFF344054),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF8FAFC))
                    .border(1.dp, BorderGray, RoundedCornerShape(10.dp))
                    .clickable(enabled = options.isNotEmpty()) { menuOpen = true }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = label,
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timeText,
                    color = Color(0xFF101828),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = Color.White,
                modifier = Modifier.heightIn(max = 320.dp)
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        enabled = option.enabled,
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = clockLabel(option.minute),
                                    fontSize = 13.sp,
                                    fontWeight = if (option.minute == selectedMinute) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        !option.enabled -> Color(0xFF98A2B3)
                                        option.minute == selectedMinute -> TealAccent
                                        else -> TextNavyDark
                                    }
                                )
                                if (!option.enabled && option.note != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = option.note, fontSize = 11.sp, color = Color(0xFF98A2B3))
                                }
                            }
                        },
                        onClick = {
                            menuOpen = false
                            onSelect(option.minute)
                        }
                    )
                }
            }
        }
    }
}

/** Chữ nhỏ cạnh giờ bị khóa trong menu. */
private fun slotNote(state: SlotState): String? = when (state) {
    SlotState.FREE -> null
    SlotState.APPROVED -> "Occupied"
    SlotState.PENDING -> "Pending"
    SlotState.UNAVAILABLE -> "Unavailable"
}

@Composable
private fun SummaryDetailRow(
    label: String,
    value: String,
    valueColor: Color = TextNavyDark
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = TextMuted,
            fontSize = 12.sp
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Preview(showBackground = true, widthDp = 428, heightDp = 926)
@Composable
fun FacilityDetailsScreenPreview() {
    // Dữ liệu mẫu chỉ cho Preview: 09:00–10:00 đã duyệt, 13:00–14:30 chờ duyệt
    val day = daysFromCivil(2030, 1, 15)
    val occupied = listOf(
        OccupiedRange(TimeRange(epochMsAt(day, 9 * 60), epochMsAt(day, 10 * 60)), pending = false),
        OccupiedRange(TimeRange(epochMsAt(day, 13 * 60), epochMsAt(day, 14 * 60 + 30)), pending = true),
    )
    val free = listOf(
        TimeRange(epochMsAt(day, 7 * 60), epochMsAt(day, 9 * 60)),
        TimeRange(epochMsAt(day, 10 * 60), epochMsAt(day, 13 * 60)),
        TimeRange(epochMsAt(day, 14 * 60 + 30), epochMsAt(day, 21 * 60)),
    )
    val sample = DayAvailability(
        epochDay = day,
        openMinutes = DEFAULT_OPENING_MINUTES,
        closeMinutes = DEFAULT_CLOSING_MINUTES,
        maxDurationMinutes = 120,
        slots = slotStates(day, DEFAULT_OPENING_MINUTES, DEFAULT_CLOSING_MINUTES, occupied, free),
        free = free,
        blockedReason = null,
    )
    MaterialTheme {
        FacilityDetailsScreen(
            userName = "Nguyễn An",
            dayOptions = listOf(day, day + 1, day + 2),
            selectedDay = day,
            availability = AvailabilityUiState.Ready(sample),
            selection = TimeSelection(10 * 60, 11 * 60)
        )
    }
}