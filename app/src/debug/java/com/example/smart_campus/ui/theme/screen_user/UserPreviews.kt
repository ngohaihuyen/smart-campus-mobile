package com.example.smart_campus.ui.theme.screen_user

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.User
import com.example.smart_campus.viewmodel.*
import java.time.Instant

private val previewFacilities = listOf(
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

@Preview(showBackground = true, widthDp = 428, heightDp = 926)
@Composable
private fun LoginScreenPreview() {
    MaterialTheme {
        LoginScreen(onLoginClick = { _, _ -> })
    }
}

@Preview(showBackground = true, widthDp = 428, heightDp = 926)
@Composable
private fun UserDashboardScreenPreview() {
    MaterialTheme {
        UserDashboardScreen(userName = "Nguyễn An", state = DashboardUiState(), onRetry = {})
    }
}

@Preview(showBackground = true, widthDp = 428, heightDp = 926)
@Composable
private fun UserFacilitiesScreenPreview() {
    MaterialTheme {
        Scaffold(
            bottomBar = {
                UserBottomNavBar(selectedIndex = 1, onTabSelected = {})
            }
        ) { innerPadding ->
            UserFacilitiesScreen(
                userName = "Nguyễn An",
                bottomPadding = innerPadding.calculateBottomPadding(),
                uiState = FacilitiesUiState.Success(previewFacilities),
                onCheckFreeRooms = { _, _ -> FreeRoomsState.Ready(emptySet()) }
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 428, heightDp = 926)
@Composable
private fun FacilityDetailsScreenPreview() {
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
        openMinutes = 7 * 60,
        closeMinutes = 21 * 60,
        maxDurationMinutes = 120,
        slots = slotStates(day, 7 * 60, 21 * 60, occupied, free),
        free = free,
        blockedReason = null,
    )
    MaterialTheme {
        FacilityDetailsScreen(
            facility = previewFacilities.first(),
            userName = "Nguyễn An",
            dayOptions = listOf(day, day + 1, day + 2),
            selectedDay = day,
            availability = AvailabilityUiState.Ready(sample),
            selection = TimeSelection(10 * 60, 11 * 60)
        )
    }
}

@Preview(showBackground = true, widthDp = 428, heightDp = 926)
@Composable
private fun MyBookingsScreenPreview() {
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

@Preview(showBackground = true, widthDp = 428, heightDp = 926)
@Composable
private fun UserProfileScreenPreview() {
    MaterialTheme {
        Scaffold(bottomBar = { UserBottomNavBar(selectedIndex = 3, onTabSelected = {}) }) { innerPadding ->
            UserProfileScreen(
                user = User("1", "Nguyễn An", "student1@example.test", Role.STUDENT, Instant.parse("2026-12-21T09:00:00Z")),
                bottomPadding = innerPadding.calculateBottomPadding()
            )
        }
    }
}
