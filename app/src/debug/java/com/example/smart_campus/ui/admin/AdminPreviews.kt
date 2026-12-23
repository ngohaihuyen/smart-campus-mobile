package com.example.smart_campus.ui.admin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.User
import java.time.Instant

/** Standalone Previews receive the same persistent tab bar as the actual Admin Navigation. */
@Composable
private fun AdminStandalonePreview(tab: AdminTab, content: @Composable () -> Unit) {
    Scaffold(containerColor = AdminColors.Background,
        bottomBar = { AdminBottomBar(selected = tab, onSelect = {}) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) { content() }
    }
}

// Preview fixtures only.
private fun exampleBookings(): List<AdminBooking> = listOf(
    AdminBooking("BK-0148", "Nguyen Khac Admin", "1", "Study Room 801", "25 Nov 2026", "09:00", "10:00", "Group project discussion"),
    AdminBooking("BK-0149", "Nguyen Van A", "2", "Meeting Room 506", "25 Nov 2026", "10:30", "11:00", "Team discussion"),
    AdminBooking("BK-0150", "Le Thi Mai", "3", "Lecture Hall A21", "26 Nov 2026", "08:00", "09:30", "Study group"),
    AdminBooking("BK-0145", "Tran Thi B", "4", "Computer Lab C201", "17 Nov 2026", "13:00", "14:00", "Course project", BookingStatus.APPROVED),
    AdminBooking("BK-0142", "Pham Van C", "5", "Lecture Hall A21", "16 Nov 2026", "14:00", "15:30", "Group study", BookingStatus.REJECTED, "Room unavailable"),
    AdminBooking("BK-0138", "Nguyen Thi D", "6", "Study Room 801", "15 Nov 2026", "16:00", "17:00", "Discussion", BookingStatus.CANCELLED)
)

private fun exampleFacilities(): List<AdminFacility> = listOf(
    AdminFacility("1", "Lecture Hall A21", "Lecture Hall", "Building A, Floor 2", 120, "Large lecture hall with flexible seating", AccessPolicy.ALL),
    AdminFacility("2", "Study Room 801", "Study Room", "Building B, Floor 8", 20, "Small group discussion room", AccessPolicy.ALL),
    AdminFacility("3", "Meeting Room 506", "Meeting Room", "Building B, Floor 5", 24, "Room for meetings and presentations", AccessPolicy.TEACHER_ONLY),
    AdminFacility("4", "Computer Lab C201", "Computer Lab", "Building C, Floor 2", 40, "Computer practice room", AccessPolicy.TEACHER_ONLY),
    AdminFacility("5", "Lecture Hall A22", "Lecture Hall", "Building A, Floor 2", 90, "Temporarily under maintenance", AccessPolicy.ALL, FacilityStatus.UNAVAILABLE, "MAINTENANCE")
)

@Preview(name = "Admin Home", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun AdminHomePreview() {
    MaterialTheme { AdminStandalonePreview(AdminTab.HOME) { AdminHomeScreen(exampleBookings(), exampleFacilities().size, {}, {}) } }
}

@Preview(name = "Admin Booking", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun AdminBookingPreview() {
    MaterialTheme {
        AdminStandalonePreview(AdminTab.BOOKING) {
            AdminBookingScreen(
                bookings = exampleBookings(),
                onOpenDetail = {},
                onApprove = {},
                onReject = { _, _ -> },
                onOpenHistory = {}
            )
        }
    }
}

@Preview(name = "Admin Booking Detail", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun AdminBookingDetailPreview() {
    MaterialTheme { AdminStandalonePreview(AdminTab.BOOKING) { AdminBookingDetailScreen(exampleBookings().first(), {}, {}, { _, _ -> }) } }
}

@Preview(name = "Approval confirmation", showBackground = true)
@Composable private fun ApprovePreview() { MaterialTheme { AdminApproveDialog({}, {}, exampleBookings().first()) } }

@Preview(name = "Reject reason", showBackground = true)
@Composable private fun RejectPreview() { MaterialTheme { AdminRejectDialog({}, {}, exampleBookings().first()) } }

@Preview(name = "Admin Facilities", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun AdminFacilitiesPreview() {
    MaterialTheme {
        AdminStandalonePreview(AdminTab.FACILITIES) {
            AdminFacilitiesScreen(
                facilities = exampleFacilities(),
                onAddFacility = {},
                onEditFacility = {}
            )
        }
    }
}

@Preview(name = "Admin Add Facility", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun AdminAddFacilityPreview() {
    MaterialTheme {
        AdminStandalonePreview(AdminTab.FACILITIES) {
            AdminAddFacilityScreen(onBack = {}, onSave = {})
        }
    }
}

@Preview(name = "Admin Profile", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun AdminProfilePreview() {
    MaterialTheme {
        AdminStandalonePreview(AdminTab.PROFILE) {
            AdminProfileScreen(User("4", "Admin Demo", "admin@example.test", Role.ADMIN, Instant.parse("2026-12-21T09:00:00Z")), {})
        }
    }
}
