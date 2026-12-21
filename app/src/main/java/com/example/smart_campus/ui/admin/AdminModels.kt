package com.example.smart_campus.ui.admin

import com.example.smart_campus.data.repository.AdminData
import com.example.smart_campus.model.dto.CreateFacilityRequest
import com.example.smart_campus.model.dto.Facility
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class BookingStatus { PENDING, APPROVED, REJECTED, CANCELLED }
enum class AccessPolicy { ALL, TEACHER_ONLY }
enum class FacilityStatus { ACTIVE, UNAVAILABLE }

data class AdminBooking(
    val id: String,
    val requester: String,
    val userId: String,
    val facility: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val purpose: String,
    val status: BookingStatus = BookingStatus.PENDING,
    val rejectionReason: String? = null,
    val submitted: String = "",
    val reviewed: String? = null,
    val cancelled: String? = null,
    val roomUnavailable: Boolean = false
)

data class AdminFacility(
    val id: String,
    val name: String,
    val type: String,
    val location: String,
    val capacity: Int,
    val description: String,
    val accessPolicy: AccessPolicy = AccessPolicy.ALL,
    val operationalStatus: FacilityStatus = FacilityStatus.ACTIVE,
    val unavailableReason: String? = null,
    val unavailableNote: String? = null
)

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
    FacilityStatus.valueOf(operationalStatus), unavailableReason, unavailableNote
)

internal fun AdminFacility.request() = CreateFacilityRequest(
    name, type, location, capacity, description.ifBlank { null }, accessPolicy.name, operationalStatus.name,
    unavailableReason, unavailableNote
)
