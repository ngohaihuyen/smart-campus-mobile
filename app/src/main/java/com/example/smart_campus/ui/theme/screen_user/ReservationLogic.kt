package com.example.smart_campus.ui.theme.screen_user

import com.example.smart_campus.model.dto.Booking

// Shared by Dashboard and My Bookings. An ongoing booking is no longer upcoming.
internal fun Booking.upcomingRange(now: Long): TimeRange? {
    if (status != "PENDING" && status != "APPROVED") return null
    val start = parseApiTime(startTime) ?: return null
    val end = parseApiTime(endTime) ?: return null
    return if (start > now && end > start) TimeRange(start, end) else null
}

data class UserReservationUiModel(
    val booking: Booking,
    val facility: UserFacilityUiModel?,
    val date: String,
    val timeSlot: String,
    val duration: String,
    val status: BookingStatusType,
    val upcomingStart: Long?,
    val isPast: Boolean,
    val canCancel: Boolean,
) {
    val id get() = booking.bookingId
    val facilityName get() = facility?.name ?: booking.facilityName?.takeIf { it.isNotBlank() }
        ?: "Room #${booking.facilityId}"
    val category get() = facility?.category.orEmpty()
}

internal fun Booking.canCancelAt(now: Long): Boolean =
    status == "PENDING" || (status == "APPROVED" && (parseApiTime(startTime) ?: Long.MIN_VALUE) > now)

internal fun Booking.toReservation(facility: UserFacilityUiModel?, now: Long): UserReservationUiModel {
    val start = parseApiTime(startTime)
    val end = parseApiTime(endTime)
    val interval = if (start != null && end != null && end > start) TimeRange(start, end) else null
    return UserReservationUiModel(
        booking = this,
        facility = facility,
        date = interval?.let { dateShortLabel(campusDay(it.startMs)) } ?: "—",
        timeSlot = interval?.let {
            "${clockLabel(campusMinuteOfDay(it.startMs))} – ${clockLabel(campusMinuteOfDay(it.endMs))}"
        } ?: "—",
        duration = interval?.let { durationLabel(((it.endMs - it.startMs) / 60_000L).toInt()) }.orEmpty(),
        status = BookingStatusType.entries.firstOrNull { it.name == status } ?: BookingStatusType.UNKNOWN,
        upcomingStart = upcomingRange(now)?.startMs,
        isPast = interval != null && interval.endMs <= now,
        canCancel = canCancelAt(now)
    )
}

enum class ReservationFilter(val label: String) {
    ALL("All"), UPCOMING("Upcoming"), PAST("Past"), PENDING("Pending"),
    APPROVED("Approved"), REJECTED("Rejected"), CANCELLED("Cancelled")
}

internal fun List<UserReservationUiModel>.filteredBy(
    filter: ReservationFilter,
    query: String
): List<UserReservationUiModel> {
    val search = query.trim()
    val matches = filter { item ->
        val selected = when (filter) {
            ReservationFilter.ALL -> true
            ReservationFilter.UPCOMING -> item.upcomingStart != null
            ReservationFilter.PAST -> item.isPast
            else -> item.status.name == filter.name
        }
        selected && (search.isEmpty() || item.facilityName.contains(search, ignoreCase = true) ||
            item.category.contains(search, ignoreCase = true) || item.date.contains(search, ignoreCase = true) ||
            item.booking.reason.contains(search, ignoreCase = true))
    }
    return if (filter == ReservationFilter.UPCOMING) matches.sortedBy { it.upcomingStart } else matches
}
