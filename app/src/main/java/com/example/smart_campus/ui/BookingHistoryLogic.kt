package com.example.smart_campus.ui

import com.example.smart_campus.model.dto.Booking
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.time.format.DateTimeFormatter
import java.util.Locale

private val campus = ZoneId.of("Asia/Ho_Chi_Minh")
private val date = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val timestamp = DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm", Locale.ENGLISH)
private fun String?.instantOrNull(): Instant? = try {
    this?.let(Instant::parse)
} catch (_: DateTimeParseException) {
    null
}
private fun Instant.campusTime() = atZone(campus)
private const val PAGE_SIZE = 20

internal data class BookingSchedule(val date: String, val time: String)

internal fun Booking.schedule(): BookingSchedule {
    val start = startTime.instantOrNull()?.campusTime()
    val end = endTime.instantOrNull()?.campusTime()
    if (start == null || end == null || !start.isBefore(end)) return BookingSchedule("—", "—")
    val first = date.format(start)
    val last = date.format(end)
    return BookingSchedule(
        if (first == last) first else "$first – $last",
        "${clock.format(start)} – ${clock.format(end)}"
    )
}

internal fun Booking.historyEvents(): List<Pair<String, String>> = buildList {
    fun event(label: String, raw: String?) {
        raw?.instantOrNull()?.let { add(label to timestamp.format(it.campusTime())) }
    }
    event("Submitted", createdAt)
    // An approved booking can later be cancelled. The API preserves both timestamps.
    when (status) {
        "APPROVED", "CANCELLED" -> event("Approved", reviewedAt)
        "REJECTED" -> event("Rejected", reviewedAt)
    }
    if (status == "CANCELLED") event("Cancelled", cancelledAt)
}

internal data class HistoryPage(
    val entries: List<Booking>,
    val total: Int,
    val page: Int,
    val pageCount: Int,
    val selected: Booking?
)

// The repositories already load all pages. Sort and convert timestamps once per
// snapshot, since users can search and change pages without another API call.
internal class BookingHistory(bookings: List<Booking>) {
    private class Row(val booking: Booking) {
        val created = booking.createdAt.instantOrNull()
        val day = booking.startTime.instantOrNull()?.campusTime()?.toLocalDate()?.toEpochDay()
    }

    // API IDs are unsigned BIGINT strings, so order equal timestamps by length then digits.
    private val rows = bookings.map(::Row).sortedWith(
        compareByDescending<Row> { it.created }
            .thenByDescending { it.booking.bookingId.length }
            .thenByDescending { it.booking.bookingId }
    )

    fun page(
        admin: Boolean,
        status: String? = null,
        day: Long? = null,
        query: String = "",
        page: Int = 1,
        selectedId: String? = null
    ): HistoryPage {
        val text = query.trim()
        val id = text.removePrefix("#")
        val matches = rows.filter { row ->
            val booking = row.booking
            (status == null || booking.status == status) &&
                (day == null || row.day == day) &&
                (text.isEmpty() || booking.bookingId == id ||
                    booking.facilityName.orEmpty().contains(text, true) ||
                    booking.reason.contains(text, true) ||
                    (admin && booking.userFullName.orEmpty().contains(text, true)))
        }
        val pages = ((matches.size + PAGE_SIZE - 1) / PAGE_SIZE).coerceAtLeast(1)
        val current = page.coerceIn(1, pages)
        val offset = (current - 1) * PAGE_SIZE
        // A review or cancellation can move the open booking out of its original filter.
        val selected = selectedId?.let { id -> rows.firstOrNull { it.booking.bookingId == id }?.booking }
        return HistoryPage(
            matches.subList(offset, minOf(offset + PAGE_SIZE, matches.size)).map { it.booking },
            matches.size, current, pages, selected
        )
    }
}
