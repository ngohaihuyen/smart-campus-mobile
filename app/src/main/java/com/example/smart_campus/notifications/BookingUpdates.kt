package com.example.smart_campus.notifications

import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.dto.Notification
import com.example.smart_campus.model.network.ApiService
import com.google.gson.JsonParseException
import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

internal data class BookingAlert(val bookingId: String, val title: String, val text: String)

private val campus = ZoneId.of("Asia/Ho_Chi_Minh")
private val day = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT).withZone(campus)
private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).withZone(campus)

private fun instant(value: String?): Instant? = try {
    value?.let(Instant::parse)
} catch (_: DateTimeParseException) {
    null
}

internal fun Booking.alertFor(owner: String): BookingAlert? {
    if (userId != owner || bookingId.isNullOrBlank()) return null
    val title = when (status) {
        "PENDING" -> "Đã gửi yêu cầu đặt phòng · Chờ duyệt"
        "APPROVED" -> "Lịch đặt đã được duyệt"
        "REJECTED" -> "Yêu cầu đặt phòng bị từ chối"
        "CANCELLED" -> "Đã hủy lịch đặt"
        else -> return null
    }
    val start = instant(startTime) ?: return null
    val end = instant(endTime) ?: return null
    if (end <= start) return null
    val text = buildString {
        append(facilityName?.takeIf { it.isNotBlank() } ?: "Phòng #$facilityId")
        append(" · ${clock.format(start)}–${clock.format(end)} · ${day.format(start)}")
        if (status == "REJECTED" && !rejectionReason.isNullOrBlank()) append("\nLý do: $rejectionReason")
    }
    return BookingAlert(bookingId, title, text)
}

// MySQL stores whole seconds. Re-read the last second to catch another decision
// committed at the same time, remembering only IDs at that boundary.
internal data class ReviewCursor(val second: Long, val ids: Set<String> = emptySet())

internal class BookingUpdates(
    private val api: ApiService,
    private val now: () -> Long = { Instant.now().epochSecond }
) {
    /** A failed page never advances the cursor. The next foreground poll retries it. */
    suspend fun poll(owner: String, previous: ReviewCursor?, deliver: (BookingAlert) -> Boolean): ReviewCursor? {
        // Start at server time on first opt-in. Do not replay the user's entire history.
        val cursor = previous ?: request {
            val response = api.checkHealth()
            val data = response.body()?.takeIf { response.isSuccessful && it.success }?.data
            instant(data?.serverTime)?.let { ReviewCursor(it.epochSecond) }
        } ?: return null
        val events = request { load(cursor) } ?: return cursor
        var saved = cursor
        for ((second, event) in events) {
            coroutineContext.ensureActive()
            val booking = event.booking ?: continue
            if (second < saved.second || (second == saved.second && booking.bookingId in saved.ids)) continue
            // The backend retains reviewed_at even if an approved booking was later cancelled.
            if (event.type != "BOOKING_APPROVED" && event.type != "BOOKING_REJECTED") continue
            if (event.type != "BOOKING_${booking.status}") continue
            val alert = booking.alertFor(owner) ?: continue
            if (!deliver(alert)) break
            saved = ReviewCursor(second, if (second == saved.second) saved.ids + alert.bookingId else setOf(alert.bookingId))
        }
        return saved
    }

    private suspend fun <T> request(block: suspend () -> T?): T? = try {
        block()
    } catch (_: IOException) {
        null
    } catch (_: JsonParseException) {
        null
    }

    private suspend fun load(cursor: ReviewCursor): List<Pair<Long, Notification>>? {
        val since = Instant.ofEpochSecond(cursor.second - 1).toString()
        val events = mutableListOf<Pair<Long, Notification>>()
        var page = 1
        var count = 0
        do {
            val response = api.getNotifications(since = since, page = page, limit = 100)
            val data = response.body()?.takeIf { response.isSuccessful && it.success }?.data ?: return null
            val items = data.items ?: return null
            if (data.page != page || data.total < 0) return null
            // Demo rows may be dated years ahead. They must never hide new reviews.
            val serverTime = response.headers().getDate("Date")?.time?.div(1000L) ?: now()
            for (item in items) {
                val second = instant(item?.createdAt)?.epochSecond ?: continue
                if (second in cursor.second..serverTime) events.add(second to item)
            }
            count += items.size
            if (count >= data.total) break
            if (items.isEmpty()) return null
            page++
        } while (true)
        return events.sortedBy { it.first }
    }
}
