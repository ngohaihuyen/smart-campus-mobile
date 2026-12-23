package com.example.smart_campus.viewmodel

import com.example.smart_campus.data.repository.AdminData
import com.example.smart_campus.model.dto.CreateFacilityRequest
import com.example.smart_campus.model.dto.Facility
import com.example.smart_campus.ui.admin.AccessPolicy
import com.example.smart_campus.ui.admin.AdminBooking
import com.example.smart_campus.ui.admin.AdminFacility
import com.example.smart_campus.ui.admin.BookingStatus
import com.example.smart_campus.ui.admin.FacilityStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val campus = ZoneId.of("Asia/Ho_Chi_Minh")
private val day = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH).withZone(campus)
private val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).withZone(campus)
private val stamp = DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm", Locale.ENGLISH).withZone(campus)

internal fun AdminData.bookingRows(): List<AdminBooking> {
    val rooms = facilities.associateBy { it.facilityId }
    return bookings.map { b ->
        val room = rooms[b.facilityId]
        val start = Instant.parse(b.startTime)
        AdminBooking(
            id = b.bookingId, requester = b.userFullName ?: "Account #${b.userId}", userId = b.userId,
            facility = room?.name ?: b.facilityName ?: "Room #${b.facilityId}",
            date = day.format(start), startTime = time.format(start), endTime = time.format(Instant.parse(b.endTime)),
            purpose = b.reason, status = BookingStatus.valueOf(b.status), rejectionReason = b.rejectionReason,
            submitted = stamp.format(Instant.parse(b.createdAt)),
            reviewed = b.reviewedAt?.let { stamp.format(Instant.parse(it)) },
            cancelled = b.cancelledAt?.let { stamp.format(Instant.parse(it)) },
            roomUnavailable = room?.operationalStatus == "UNAVAILABLE"
        )
    }
}

internal fun Facility.adminRow() = AdminFacility(
    facilityId, name, type, location, capacity, description.orEmpty(), AccessPolicy.valueOf(accessPolicy),
    FacilityStatus.valueOf(operationalStatus), unavailableReason, unavailableNote, photoVersion
)

internal fun AdminFacility.request() = CreateFacilityRequest(
    name, type, location, capacity, description.ifBlank { null }, accessPolicy.name, operationalStatus.name,
    unavailableReason, unavailableNote, newPhotoBase64
)
