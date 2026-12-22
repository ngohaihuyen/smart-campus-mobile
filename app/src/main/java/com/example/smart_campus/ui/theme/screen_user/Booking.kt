package com.example.smart_campus.ui.theme.screen_user

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smart_campus.ui.BookingHistoryDetails
import com.example.smart_campus.ui.BookingHistoryHeader
import com.example.smart_campus.ui.BookingHistoryScreen
import com.example.smart_campus.ui.theme.*
import com.example.smart_campus.viewmodel.MyBookingsUiState

enum class BookingStatusType(
    val label: String,
    val bgColor: Color,
    val textColor: Color
) {
    APPROVED("APPROVED", Color(0xFFDCFCE7), Color(0xFF15803D)),
    PENDING("PENDING", Color(0xFFFEF3C7), Color(0xFFB45309)),
    CANCELLED("CANCELLED", Color(0xFFF2F4F7), Color(0xFF475467)),
    REJECTED("REJECTED", Color(0xFFFEE4E2), Color(0xFFD92D20)),
    UNKNOWN("UNKNOWN", Color(0xFFF2F4F7), Color(0xFF475467))
}

@Composable
fun MyBookingsScreen(
    userName: String,
    bottomPadding: Dp = 0.dp,
    onBackClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onBrowseFacilitiesClick: () -> Unit = {},
    onOpenFacility: (UserFacilityUiModel) -> Unit = {},
    onHistory: () -> Unit = {},
    history: Boolean = false,
    requestedFilter: ReservationFilter? = null,
    linkedBooking: String? = null,
    onFilterConsumed: () -> Unit = {},
    uiState: MyBookingsUiState,
    cancellingId: String? = null,
    onRetry: () -> Unit = {},
    onCancelBooking: (String) -> Unit = {}
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(ReservationFilter.ALL) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var cancelId by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val tabsScroll = rememberScrollState()
    LaunchedEffect(requestedFilter, linkedBooking) {
        if (requestedFilter != null) {
            searchQuery = ""
            selectedFilter = requestedFilter
            selectedId = linkedBooking
            cancelId = null
            tabsScroll.scrollTo(0)
            listState.requestScrollToItem(0)
            onFilterConsumed()
        }
    }

    val reservations = (uiState as? MyBookingsUiState.Success)?.reservations.orEmpty()
    val filteredReservations = remember(reservations, selectedFilter, searchQuery) {
        reservations.filteredBy(selectedFilter, searchQuery)
    }
    val selected = reservations.find { it.id == selectedId }
    val target = reservations.find { it.id == cancelId && it.canCancel }
    if (target != null && cancellingId == null) {
        AlertDialog(
            onDismissRequest = { cancelId = null },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Cancel Reservation?",
                    color = TextNavyDark,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to cancel your booking for ${target.facilityName} on ${target.date} (${target.timeSlot})?",
                    color = TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCancelBooking(target.id)
                        cancelId = null
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD92D20))
                ) {
                    Text("Confirm Cancel", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelId = null }) {
                    Text("Keep Booking", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    val details: @Composable (UserReservationUiModel, () -> Unit) -> Unit = { item, close ->
        BookingHistoryHeader("Booking Details", onBack = close, onRefresh = onRetry)
        BookingHistoryDetails(item.booking) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                item.facility?.let { room ->
                    TextButton(onClick = { onOpenFacility(room) }) {
                        Text("View facility", color = TealAccent)
                    }
                }
                if (item.canCancel) {
                    TextButton(onClick = { cancelId = item.id }, enabled = cancellingId == null) {
                        Text(if (cancellingId == item.id) "Cancelling..." else "Cancel reservation",
                            color = Color(0xFFD92D20))
                    }
                }
            }
        }
    }

    if (history) {
        val data = (uiState as? MyBookingsUiState.Success)?.reservations
        BookingHistoryScreen(
            admin = false,
            bookings = remember(data) { data?.map { it.booking } },
            onBack = onBackClick,
            onRefresh = onRetry,
            error = (uiState as? MyBookingsUiState.Error)?.message,
            modifier = Modifier.background(TealGradientStart).statusBarsPadding().padding(bottom = bottomPadding)
        ) { booking, close ->
            details(reservations.first { it.id == booking.bookingId }, close)
        }
        return
    }
    if (selected != null) {
        BackHandler { selectedId = null }
        Column(
            Modifier.fillMaxSize().background(TealGradientStart).statusBarsPadding()
                .background(ScreenBgGray).padding(bottom = bottomPadding)
        ) {
            details(selected) { selectedId = null }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBgGray)
            .padding(bottom = bottomPadding)
    ) {
        // LỚP 1: Header Gradient bo cong 2 góc dưới (Cố định)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(225.dp)
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(TealGradientStart, TealGradientEnd)
                    )
                )
        )

        // LỚP 2: Phần trên cố định + Danh sách thẻ đặt phòng cuộn bên dưới
        Column(modifier = Modifier.fillMaxSize()) {
            // --- PHẦN 1: CỐ ĐỊNH ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(44.dp))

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

                    TextButton(onClick = onHistory) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = Color.White,
                            modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("History", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }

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

                Icon(
                    imageVector = Icons.Rounded.EventAvailable,
                    contentDescription = "My Bookings Icon",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "My Bookings",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Thẻ tìm kiếm & dải tab trạng thái
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = "Search my reservations...",
                                    color = TextMuted,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Search",
                                    tint = TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TealAccent,
                                unfocusedBorderColor = BorderGray,
                                focusedContainerColor = Color(0xFFF8FAFC),
                                unfocusedContainerColor = Color(0xFFF8FAFC)
                            )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(tabsScroll),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ReservationFilter.entries.forEach { tab ->
                                val isSelected = selectedFilter == tab
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (isSelected) TealAccent else Color.White)
                                        .border(
                                            width = 1.dp,
                                            color = if (isSelected) TealAccent else BorderGray,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedFilter = tab }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = tab.label,
                                        color = if (isSelected) Color.White else TextNavyDark,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (uiState) {
                            is MyBookingsUiState.Loading -> "Loading reservations..."
                            is MyBookingsUiState.Error -> "Could not load reservations"
                            is MyBookingsUiState.Success -> if (filteredReservations.size == 1) "1 reservation found"
                                else "${filteredReservations.size} reservations found"
                        },
                        color = TextNavyDark,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (searchQuery.isNotBlank() || selectedFilter != ReservationFilter.ALL) {
                        Text(
                            text = "Reset",
                            color = TealAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable {
                                searchQuery = ""
                                selectedFilter = ReservationFilter.ALL
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            // --- PHẦN 2: DANH SÁCH THẺ ĐẶT PHÒNG HOẶC EMPTY STATE ---
            if (uiState is MyBookingsUiState.Loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = TealAccent)
                }
            } else if (uiState is MyBookingsUiState.Error) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = uiState.message,
                        color = TextNavyDark,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onRetry,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary, contentColor = Color.White)
                    ) {
                        Text(text = "Try again", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            } else if (filteredReservations.isEmpty() && reservations.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Text(
                        text = "No reservations match your filters",
                        color = TextMuted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else if (filteredReservations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    EmptyBookingsCard(onBrowseClick = onBrowseFacilitiesClick)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = filteredReservations,
                        key = { it.id }
                    ) { booking ->
                        UserReservationCard(
                            booking = booking,
                            isCancelling = booking.id == cancellingId,
                            cancelEnabled = cancellingId == null,
                            modifier = Modifier.padding(horizontal = 20.dp),
                            onViewClick = { selectedId = booking.id },
                            onCancelClick = { cancelId = booking.id }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UserReservationCard(
    booking: UserReservationUiModel,
    modifier: Modifier = Modifier,
    isCancelling: Boolean,
    cancelEnabled: Boolean,
    onViewClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    val canCancel = booking.canCancel

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onViewClick() },
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Hàng 1: Tên phòng + Badge loại phòng bên trái | Badge trạng thái bên phải
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = booking.facilityName,
                        color = TextNavyDark,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Loại phòng (trống nếu không lấy được danh sách phòng)
                    if (booking.category.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFE6F2F3))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = booking.category,
                                color = TealAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(booking.status.bgColor)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = booking.status.label,
                        color = booking.status.textColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Hàng 2: Ngày đặt & Khung giờ + Thời lượng
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = "Date",
                        tint = TextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = booking.date,
                        color = Color(0xFF344054),
                        fontSize = 12.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = "Time",
                        tint = TextMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (booking.duration.isBlank()) booking.timeSlot else "${booking.timeSlot} (${booking.duration})",
                        color = Color(0xFF344054),
                        fontSize = 12.sp
                    )
                }
            }

            // Hàng 3: Cancel khi đơn đang APPROVED hoặc PENDING
            if (canCancel) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(thickness = 1.dp, color = Color(0xFFF2F4F7))
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isCancelling) "Cancelling..." else "Cancel",
                        color = if (!cancelEnabled) TextMuted else Color(0xFFD92D20),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(enabled = cancelEnabled) { onCancelClick() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyBookingsCard(onBrowseClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFF2F4F7)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.EventBusy,
                    contentDescription = "No bookings",
                    tint = TextMuted,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "No bookings yet",
                color = TextNavyDark,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "You haven't made any facility reservations yet",
                color = TextMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = onBrowseClick,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NavyPrimary,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Browse Facilities",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 428, heightDp = 926)
@Composable
fun MyBookingsScreenPreview() {
    MaterialTheme {
        Scaffold(
            bottomBar = {
                UserBottomNavBar(selectedIndex = 2, onTabSelected = {})
            }
        ) { innerPadding ->
            MyBookingsScreen(
                userName = "Nguyễn An",
                bottomPadding = innerPadding.calculateBottomPadding(),
                uiState = MyBookingsUiState.Success(emptyList())
            )
        }
    }
}