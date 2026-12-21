package com.example.smart_campus.ui.theme.screen_user

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.smart_campus.ui.theme.*
import com.example.smart_campus.viewmodel.FacilitiesUiState
import com.example.smart_campus.viewmodel.FreeRoomsState
import com.example.smart_campus.viewmodel.RoomSearch
import kotlinx.coroutines.delay

data class UserFacilityUiModel(
    val id: String,
    val name: String,
    val category: String,
    val capacity: Int,
    val location: String,
    val description: String,
    val isAvailableToday: Boolean = true,      // operationalStatus == ACTIVE
    val coverTint: Color = Color(0xFFD9E6E8),
    val teacherOnly: Boolean = false,          // accessPolicy == TEACHER_ONLY
    val statusNote: String? = null             // lý do khi phòng UNAVAILABLE
)

/** Dữ liệu mẫu chỉ dùng cho @Preview. Khi chạy app, danh sách lấy từ API (FacilitiesViewModel). */
internal val previewFacilities = listOf(
    UserFacilityUiModel(
        id = "1",
        name = "Phòng tự học A101",
        category = "Study Room",
        capacity = 30,
        location = "Tầng 1, nhà A",
        description = "Phòng học nhóm",
        coverTint = Color(0xFFD6E6E8)
    ),
    UserFacilityUiModel(
        id = "2",
        name = "Hội trường B201",
        category = "Auditorium",
        capacity = 120,
        location = "Tầng 2, nhà B",
        description = "Phòng tổ chức sự kiện và kỳ thi",
        coverTint = Color(0xFFDEE8E2),
        teacherOnly = true
    ),
    UserFacilityUiModel(
        id = "4",
        name = "Phòng thí nghiệm C301",
        category = "Laboratory",
        capacity = 25,
        location = "Tầng 3, nhà C",
        description = "",
        isAvailableToday = false,
        coverTint = Color(0xFFE2E6EE),
        teacherOnly = true,
        statusNote = "Maintenance: Bảo trì định kỳ"
    )
)

@Composable
fun UserFacilitiesScreen(
    userName: String,
    bottomPadding: Dp = 0.dp,
    uiState: FacilitiesUiState = FacilitiesUiState.Success(previewFacilities),
    onRetry: () -> Unit = {},
    onBackClick: () -> Unit = {},
    onProfileClick: () -> Unit = {},
    onViewDetailsClick: (UserFacilityUiModel, RoomSearch?) -> Unit = { _, _ -> },
    onCheckFreeRooms: suspend (List<String>, RoomSearch) -> FreeRoomsState = { _, _ -> FreeRoomsState.Ready(emptySet()) },
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(ALL_CATEGORIES) }
    var selectedCapacity by rememberSaveable { mutableStateOf(ANY_CAPACITY) }
    var activeOnly by rememberSaveable { mutableStateOf(true) }
    var appliedQuery by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(FacilitySort.NAME) }
    var selectedLocation by rememberSaveable { mutableStateOf(ALL_LOCATIONS) }
    var selectedDay by rememberSaveable { mutableStateOf<Long?>(null) }        // null = Any Date
    var selectedStartMinute by rememberSaveable { mutableStateOf<Int?>(null) } // null = Any Time; khung 1 tiếng
    var sortExpanded by remember { mutableStateOf(false) }

    // Danh sách phòng thật từ GET /api/facilities
    val allFacilities = (uiState as? FacilitiesUiState.Success)?.facilities.orEmpty()
    val categories = remember(allFacilities) { categoryOptions(allFacilities) }
    val locations = remember(allFacilities) { locationOptions(allFacilities) }
    LaunchedEffect(categories, locations, uiState) {
        if (uiState is FacilitiesUiState.Success) {
            if (selectedCategory !in categories) selectedCategory = ALL_CATEGORIES
            if (selectedLocation !in locations) selectedLocation = ALL_LOCATIONS
        }
    }
    var today by remember { mutableLongStateOf(campusDay(System.currentTimeMillis())) }
    val dayChoices = remember(today) { (0 until BOOKING_DAYS_AHEAD).map { today + it } }
    val hourChoices = remember { (DEFAULT_OPENING_MINUTES until DEFAULT_CLOSING_MINUTES step 60).toList() }
    val capacityOptions = remember { listOf(ANY_CAPACITY, LARGE_CAPACITY) }
    val sortOptions = remember { listOf(FacilitySort.NAME, FacilitySort.CAPACITY) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                today = campusDay(System.currentTimeMillis())
                if (selectedDay?.let { it !in today until (today + BOOKING_DAYS_AHEAD) } == true) {
                    selectedDay = null
                    selectedStartMinute = null
                }
                delay(60_000L)
            }
        }
    }
    val search = selectedDay?.let { RoomSearch(it, selectedStartMinute) }
    val activeIds = remember(allFacilities) { allFacilities.filter { it.isAvailableToday }.map { it.id } }
    var retry by remember { mutableIntStateOf(0) }
    // Keep results tied to this exact date, time and set of active rooms.
    var result by remember(search, activeIds, retry) { mutableStateOf<FreeRoomsState>(FreeRoomsState.Checking) }
    LaunchedEffect(lifecycle, search, activeIds, retry) {
        if (search == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            result = FreeRoomsState.Checking
            while (true) {
                result = onCheckFreeRooms(activeIds, search)
                delay(60_000L)
            }
        }
    }
    val freeRoomsState = result.takeIf { search != null }
    val freeIds = if (search == null) null else (freeRoomsState as? FreeRoomsState.Ready)?.freeFacilityIds.orEmpty()

    val filteredFacilities = remember(
        allFacilities, appliedQuery, selectedCategory, selectedCapacity, activeOnly, sort, selectedLocation, freeIds
    ) {
        filterFacilities(
            allFacilities, appliedQuery, selectedCategory, selectedCapacity, activeOnly, sort,
            location = selectedLocation,
            freeIds = freeIds,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBgGray)
            .padding(bottom = bottomPadding)
    ) {
        // LỚP 1: Header Gradient bo cong 2 góc dưới
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(235.dp)
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(TealGradientStart, TealGradientEnd)
                    )
                )
        )

        // LỚP 2: Chia màn hình thành 2 phần: Phần trên cố định + Phần dưới chỉ cuộn thẻ phòng
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // --- PHẦN 1: (Header + Thẻ tìm kiếm & bộ lọc + Thanh đếm kết quả) ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(44.dp))

                // Hàng trên cùng: Nút Back bên trái + Pill User bên phải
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

                // Biểu tượng tòa nhà & Tiêu đề chính giữa Header
                Icon(
                    imageVector = Icons.Rounded.AccountBalance,
                    contentDescription = "Facilities Icon",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text("Facilities", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)

                Spacer(modifier = Modifier.height(16.dp))

                // THẺ TÌM KIẾM & BỘ LỌC (Cố định, đè lên mép dưới bo cong của Header)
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
                                    text = "Search name, location, category...",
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterDropdownChip(
                                selected = selectedCategory,
                                options = categories,
                                modifier = Modifier.weight(1f),
                                onOptionSelected = { selectedCategory = it }
                            )
                            FilterDropdownChip(
                                selected = selectedCapacity,
                                options = capacityOptions,
                                modifier = Modifier.weight(1f),
                                onOptionSelected = { selectedCapacity = it }
                            )
                            AvailabilityToggleChip(
                                checked = activeOnly,
                                modifier = Modifier.weight(1.1f),
                                onToggle = { activeOnly = !activeOnly }
                            )
                        }

                        // Địa điểm + ngày + giờ: chọn đủ ngày và giờ thì ẩn các phòng đã có người đặt
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterMenuChip(
                                label = selectedLocation,
                                options = locations,
                                modifier = Modifier.weight(1.2f),
                                onSelect = { selectedLocation = locations[it] }
                            )
                            FilterMenuChip(
                                label = selectedDay?.let { dateChipLabel(it, today) } ?: ANY_DATE,
                                options = listOf(ANY_DATE) + dayChoices.map { dateChipLabel(it, today) },
                                modifier = Modifier.weight(1f),
                                onSelect = { index -> selectedDay = if (index == 0) null else dayChoices[index - 1] }
                            )
                            FilterMenuChip(
                                label = selectedStartMinute?.let { hourRangeLabel(it) } ?: ANY_TIME,
                                options = listOf(ANY_TIME) + hourChoices.map { hourRangeLabel(it) },
                                modifier = Modifier.weight(1f),
                                onSelect = { index -> selectedStartMinute = if (index == 0) null else hourChoices[index - 1] }
                            )
                        }
                        if (freeRoomsState is FreeRoomsState.Error) {
                            Text(
                                text = freeRoomsState.message,
                                color = Color(0xFFD92D20),
                                fontSize = 11.sp
                            )
                        } else if (freeRoomsState is FreeRoomsState.Ready && freeRoomsState.failedCount > 0) {
                            Text("Could not check ${freeRoomsState.failedCount} facilities. Apply filters to retry.", color = TextMuted, fontSize = 11.sp)
                        } else if (selectedDay == null && selectedStartMinute != null) {
                            Text(text = "Chọn thêm ngày để ẩn các phòng đã có người đặt", color = TextMuted, fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                appliedQuery = searchQuery.trim()
                                if (search != null) retry++
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NavyPrimary,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = "Apply Filters",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Hàng đếm kết quả & Sắp xếp (Cố định ngay bên trên danh sách cuộn)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (uiState) {
                            is FacilitiesUiState.Loading -> "Loading facilities..."
                            is FacilitiesUiState.Error -> "Could not load facilities"
                            is FacilitiesUiState.Success -> when {
                                freeRoomsState is FreeRoomsState.Checking -> "Checking free rooms..."
                                freeRoomsState is FreeRoomsState.Error -> "Availability unknown"
                                search != null -> "${filteredFacilities.size} bookable · ${dateChipLabel(search.epochDay, today)}"
                                else -> "${filteredFacilities.size} facilities found"
                            }
                        },
                        color = TextNavyDark,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )

                    // Bấm để mở menu chọn cách sắp xếp
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { sortExpanded = true }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sort: ${sort.label}",
                                color = TealAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = TealAccent,
                                modifier = Modifier
                                    .size(16.dp)
                                    .rotate(if (sortExpanded) 180f else 0f)
                            )
                        }

                        DropdownMenu(
                            expanded = sortExpanded,
                            onDismissRequest = { sortExpanded = false },
                            modifier = Modifier.widthIn(min = 140.dp),
                            containerColor = Color.White,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            sortOptions.forEach { option ->
                                val isSelected = option == sort
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) TealAccent else TextNavyDark
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = TealAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        sort = option
                                        sortExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }

            // --- PHẦN 2: DANH SÁCH THẺ PHÒNG ---
            when (uiState) {
                is FacilitiesUiState.Loading -> FacilitiesMessage(modifier = Modifier.weight(1f)) {
                    CircularProgressIndicator(color = TealAccent)
                }

                is FacilitiesUiState.Error -> FacilitiesMessage(modifier = Modifier.weight(1f)) {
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

                is FacilitiesUiState.Success -> if (freeRoomsState is FreeRoomsState.Checking) {
                    FacilitiesMessage(modifier = Modifier.weight(1f)) { CircularProgressIndicator(color = TealAccent) }
                } else if (freeRoomsState is FreeRoomsState.Error) {
                    FacilitiesMessage(modifier = Modifier.weight(1f)) {
                        TextButton(onClick = { retry++ }) { Text("Try again") }
                    }
                } else if (filteredFacilities.isEmpty()) {
                    FacilitiesMessage(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (allFacilities.isEmpty()) "No facilities yet" else "No facilities match your filters",
                            color = TextMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(
                            items = filteredFacilities,
                            key = { it.id }
                        ) { facility ->
                            UserFacilityCard(
                                facility = facility,
                                modifier = Modifier.padding(horizontal = 20.dp),
                                onViewDetailsClick = { onViewDetailsClick(facility, search) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** "09:00–10:00" (bộ lọc giờ theo khung 1 tiếng). */
private fun hourRangeLabel(startMinute: Int): String = "${clockLabel(startMinute)}–${clockLabel(startMinute + 60)}"

/** Nút lọc mở menu chọn (địa điểm / ngày / giờ). [onSelect] nhận vị trí trong [options]. */
@Composable
private fun FilterMenuChip(
    label: String,
    options: List<String>,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit
) {
    FilterDropdownChip(
        selected = label,
        options = options,
        modifier = modifier,
        onOptionSelected = { onSelect(options.indexOf(it)) }
    )
}

/** Khung giữa màn hình cho trạng thái đang tải / lỗi / danh sách rỗng. */
@Composable
private fun FacilitiesMessage(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        content = content
    )
}

@Composable
private fun FilterDropdownChip(
    selected: String,
    options: List<String>,
    onOptionSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .border(
                    width = 1.dp,
                    color = if (expanded) TealAccent else BorderGray,
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable(enabled = options.isNotEmpty()) { expanded = true }
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = selected,
                color = TextNavyDark,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = if (expanded) TealAccent else TextMuted,
                modifier = Modifier
                    .size(14.dp)
                    .rotate(if (expanded) 180f else 0f)
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 160.dp).heightIn(max = 320.dp),
            containerColor = Color.White,
            shape = RoundedCornerShape(12.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) TealAccent else TextNavyDark
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = TealAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        onOptionSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun AvailabilityToggleChip(
    checked: Boolean,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit
) {
    val bgColor = if (checked) Color(0xFFE6F2F3) else Color.White
    val borderColor = if (checked) TealAccent else BorderGray
    val textColor = if (checked) TealAccent else TextNavyDark

    Row(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable { onToggle() }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Active only",
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (checked) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = TealAccent,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun UserFacilityCard(
    facility: UserFacilityUiModel,
    modifier: Modifier = Modifier,
    onViewDetailsClick: () -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 6.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Khung ảnh bìa phòng (Có thể thay bằng AsyncImage / Image painterResource khi gắn ảnh thật)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
                    .background(facility.coverTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apartment,
                    contentDescription = facility.name,
                    tint = TealGradientStart.copy(alpha = 0.45f),
                    modifier = Modifier.size(48.dp)
                )
            }

            // Phần thân thông tin bên dưới ảnh
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Hàng 1: Badge loại phòng + Sức chứa
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFFE6F2F3))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = facility.category,
                            color = TealAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.People,
                            contentDescription = "Capacity",
                            tint = TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${facility.capacity} people",
                            color = TextNavyDark,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Tên phòng
                Text(
                    text = facility.name,
                    color = TextNavyDark,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Vị trí
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = "Location",
                        tint = TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = facility.location,
                        color = TextMuted,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Mô tả ngắn
                if (facility.description.isNotBlank()) {
                    Text(
                        text = facility.description,
                        color = TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Phòng chỉ giảng viên được đặt (accessPolicy = TEACHER_ONLY)
                if (facility.teacherOnly) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Teachers only",
                        color = NavyPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                // Phòng đang ngừng hoạt động (operationalStatus = UNAVAILABLE) + lý do
                facility.statusNote?.let { note ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = note,
                        color = Color(0xFFB3261E),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Nút VIEW DETAILS
                Button(
                    onClick = onViewDetailsClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NavyPrimary,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "VIEW DETAILS",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 428, heightDp = 926)
@Composable
fun UserFacilitiesScreenPreview() {
    MaterialTheme {
        Scaffold(
            bottomBar = {
                UserBottomNavBar(selectedIndex = 1, onTabSelected = {})
            }
        ) { innerPadding ->
            UserFacilitiesScreen(userName = "Nguyễn An", bottomPadding = innerPadding.calculateBottomPadding())
        }
    }
}