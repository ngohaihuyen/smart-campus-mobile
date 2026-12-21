package com.example.smart_campus.ui.admin

// Preview fixtures only.
internal fun exampleBookings(): List<AdminBooking> = listOf(
    AdminBooking("BK-0148", "Nguyen Khac Admin", "1", "Study Room 801", "25 Nov 2026", "09:00", "10:00", "Group project discussion"),
    AdminBooking("BK-0149", "Nguyen Van A", "2", "Meeting Room 506", "25 Nov 2026", "10:30", "11:00", "Team discussion"),
    AdminBooking("BK-0150", "Le Thi Mai", "3", "Lecture Hall A21", "26 Nov 2026", "08:00", "09:30", "Study group"),
    AdminBooking("BK-0145", "Tran Thi B", "4", "Computer Lab C201", "17 Nov 2026", "13:00", "14:00", "Course project", BookingStatus.APPROVED),
    AdminBooking("BK-0142", "Pham Van C", "5", "Lecture Hall A21", "16 Nov 2026", "14:00", "15:30", "Group study", BookingStatus.REJECTED, "Room unavailable"),
    AdminBooking("BK-0138", "Nguyen Thi D", "6", "Study Room 801", "15 Nov 2026", "16:00", "17:00", "Discussion", BookingStatus.CANCELLED)
)

internal fun exampleFacilities(): List<AdminFacility> = listOf(
    AdminFacility("1", "Lecture Hall A21", "Lecture Hall", "Building A, Floor 2", 120, "Large lecture hall with flexible seating", AccessPolicy.ALL),
    AdminFacility("2", "Study Room 801", "Study Room", "Building B, Floor 8", 20, "Small group discussion room", AccessPolicy.ALL),
    AdminFacility("3", "Meeting Room 506", "Meeting Room", "Building B, Floor 5", 24, "Room for meetings and presentations", AccessPolicy.TEACHER_ONLY),
    AdminFacility("4", "Computer Lab C201", "Computer Lab", "Building C, Floor 2", 40, "Computer practice room", AccessPolicy.TEACHER_ONLY),
    AdminFacility("5", "Lecture Hall A22", "Lecture Hall", "Building A, Floor 2", 90, "Temporarily under maintenance", AccessPolicy.ALL, FacilityStatus.UNAVAILABLE, "MAINTENANCE")
)
