package com.example.smart_campus.notifications

import com.example.smart_campus.model.dto.ApiResponse
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.dto.Health
import com.example.smart_campus.model.dto.Notification
import com.example.smart_campus.model.dto.PageResponse
import com.example.smart_campus.model.network.ApiService
import com.google.gson.Gson
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class BookingUpdatesTest {
    private val start = Instant.parse("2026-12-21T14:00:00Z").epochSecond
    private val owner = "1"
    private val booking = Booking(
        bookingId = "21", userId = owner, facilityId = "1", facilityName = "A101",
        startTime = "2026-12-22T02:00:00Z", endTime = "2026-12-22T03:00:00Z",
        reason = "Study", status = "APPROVED", createdAt = "", updatedAt = ""
    )
    private val alerts = mutableListOf<BookingAlert>()
    private fun event(id: String, offset: Long = 1, row: Booking = booking) = Notification(
        "BOOKING_${row.status}", "ok", Instant.ofEpochSecond(start + offset).toString(), row.copy(bookingId = id)
    )
    private fun page(vararg items: Notification) = PageResponse(items.toList(), 1, 100, items.size)

    private fun updates(respond: (HttpUrl) -> Any): BookingUpdates {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val result = respond(request.url)
            val json = Gson().toJson(ApiResponse(true, "ok", result, null))
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(json.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.test/api/").client(http)
            .addConverterFactory(GsonConverterFactory.create()).build().create(ApiService::class.java)
        return BookingUpdates(api) { start + 100 }
    }

    @Test
    fun successfulBookingAndCancellationUseCampusTimeAndCorrectOwner() {
        val pending = booking.copy(status = "PENDING")
        val result = requireNotNull(pending.alertFor(owner))
        assertEquals("A101 · 09:00–10:00 · 22/12/2026", result.text)
        assertTrue(result.title.contains("Chờ duyệt"))
        assertTrue(booking.copy(status = "CANCELLED").alertFor(owner)!!.title.contains("Đã hủy"))
        assertNull(pending.alertFor("2"))
        assertNull(booking.copy(startTime = "invalid").alertFor(owner))
        assertNull(booking.copy(status = "UNKNOWN").alertFor(owner))
    }

    @Test
    fun firstOptInUsesServerClockAndIgnoresHistoryAndFutureSeeds() = runBlocking {
        val urls = mutableListOf<HttpUrl>()
        val feed = updates { url ->
            urls.add(url)
            if (url.encodedPath == "/api/health") Health(Instant.ofEpochSecond(start).toString())
            else page(event("4", 999999), event("3", 0), event("2", -1))
        }
        val cursor = feed.poll(owner, null, alerts::add)
        assertEquals("2026-12-21T13:59:59Z", urls.last().queryParameter("since"))
        assertEquals("/api/notifications", urls.last().encodedPath)
        assertEquals(ReviewCursor(start, setOf("3")), cursor)
        assertEquals("3", alerts.single().bookingId)
    }

    @Test
    fun decisionsInSameSecondAcrossPollsAreShownOnce() = runBlocking {
        var current = page(event("1"))
        val feed = updates { current }
        val first = feed.poll(owner, ReviewCursor(start), alerts::add)
        current = page(event("2"), event("1"), event("1"))
        val second = feed.poll(owner, first, alerts::add)
        assertEquals(second, feed.poll(owner, second, alerts::add))
        assertEquals(listOf("1", "2"), alerts.map { it.bookingId })
        assertEquals(ReviewCursor(start + 1, setOf("1", "2")), second)
    }

    @Test
    fun handlesRejectionReasonAndSkipsCancelledAndForeignBookings() = runBlocking {
        val rejected = booking.copy(status = "REJECTED", rejectionReason = "Trùng lịch")
        val feed = updates {
            page(event("1", row = rejected), event("2", row = booking.copy(userId = "2")),
                event("3", row = booking.copy(status = "CANCELLED")).copy(type = "BOOKING_APPROVED"),
                event("4").copy(type = "OTHER"))
        }
        feed.poll(owner, ReviewCursor(start), alerts::add)
        assertTrue(alerts.single().text.contains("Trùng lịch"))
        assertTrue(alerts.single().title.contains("từ chối"))
    }

    @Test
    fun failedSecondPageCanRetryWithoutLossOrDuplicates() = runBlocking {
        var offline = true
        val feed = updates { url ->
            val number = url.queryParameter("page")!!.toInt()
            if (number == 2 && offline) throw IOException("offline")
            PageResponse(listOf(if (number == 1) event("2", 2) else event("1")), number, 1, 2)
        }
        val previous = ReviewCursor(start)
        assertEquals(previous, feed.poll(owner, previous, alerts::add))
        assertTrue(alerts.isEmpty())
        offline = false
        assertEquals(ReviewCursor(start + 2, setOf("2")), feed.poll(owner, previous, alerts::add))
        assertEquals(listOf("1", "2"), alerts.map { it.bookingId })
    }

    @Test
    fun revokedPermissionOrAccountSwitchDoesNotConsumeUndeliveredReview() = runBlocking {
        val feed = updates { page(event("2", 2), event("1")) }
        val previous = feed.poll(owner, ReviewCursor(start)) { it.bookingId == "1" }
        assertEquals(ReviewCursor(start + 1, setOf("1")), previous)
        feed.poll(owner, previous, alerts::add)
        assertEquals("2", alerts.single().bookingId)
    }

    @Test
    fun firstPageOfflineRetainsFirstOptInBoundary() = runBlocking {
        val feed = updates {
            if (it.encodedPath.endsWith("health")) Health(Instant.ofEpochSecond(start).toString())
            else throw IOException("offline")
        }
        assertEquals(ReviewCursor(start), feed.poll(owner, null, alerts::add))
        assertTrue(alerts.isEmpty())
    }
}
