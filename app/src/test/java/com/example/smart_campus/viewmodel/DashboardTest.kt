package com.example.smart_campus.viewmodel

import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.data.repository.FacilityRepository
import com.example.smart_campus.model.dto.ApiResponse
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.dto.Facility
import com.example.smart_campus.model.dto.PageResponse
import com.example.smart_campus.model.network.ApiService
import com.google.gson.Gson
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class DashboardTest {
    private val now = Instant.parse("2030-01-14T12:00:00Z").toEpochMilli()
    private val room = Facility(
        "1", "Phòng tự học A101", "STUDY_ROOM", "Tầng 1", 30, accessPolicy = "ALL",
        operationalStatus = "ACTIVE", createdAt = "", updatedAt = ""
    )
    private val hall = room.copy(
        facilityId = "2", name = "Hội trường B201", type = "AUDITORIUM", accessPolicy = "TEACHER_ONLY"
    )
    private val pending = Booking(
        "1", "1", "1", facilityName = room.name, startTime = "2030-01-15T02:00:00Z",
        endTime = "2030-01-15T03:00:00Z", reason = "Học nhóm", status = "PENDING",
        createdAt = "", updatedAt = ""
    )

    @Test
    fun countsOnlyTheSignedInUsersBookingsAndActiveRooms() {
        val bookings = listOf(
            pending, pending.copy(bookingId = "2", userId = "2"),
            pending.copy(bookingId = "3", status = "REJECTED"),
            pending.copy(bookingId = "4", status = "CANCELLED"),
        )
        val rooms = listOf(room, hall, room.copy(facilityId = "3", operationalStatus = "UNAVAILABLE"))
        val state = dashboardFor("1", bookings, rooms, now)
        val summary = requireNotNull(state.bookings)
        assertEquals(3, summary.total)
        assertEquals(1, summary.pending)
        assertEquals(1, summary.upcoming)
        assertEquals(2, state.availableSpaces)
        assertEquals("Jan 15, 2030 • 09:00 – 10:00", summary.nextBookings.single().dateTimeText)
        assertEquals("1", summary.nextBookings.single().facility?.id)
    }

    @Test
    fun showsTwoSoonestInCampusTimeButCountsAllUpcomingBookings() {
        val first = pending.copy(
            bookingId = "3", facilityId = "2", facilityName = null, status = "APPROVED",
            startTime = "2030-01-14T17:15:00Z", endTime = "2030-01-14T17:45:00Z"
        )
        val last = pending.copy(
            bookingId = "2", startTime = "2030-01-15T12:00:00+07:00", endTime = "2030-01-15T13:00:00+07:00"
        )
        val summary = requireNotNull(dashboardFor("1", listOf(last, pending, first), listOf(room, hall), now).bookings)
        assertEquals(3, summary.upcoming)
        assertEquals(listOf("3", "1"), summary.nextBookings.map { it.id })
        val item = summary.nextBookings.first()
        assertEquals("Jan 15, 2030 • 00:15 – 00:45", item.dateTimeText)
        assertEquals("APPROVED", item.status)
        assertEquals(hall.name, item.facilityName)
        assertEquals("2", item.facility?.id)
        assertTrue(item.facility!!.teacherOnly)
    }

    @Test
    fun startedAndInvalidIntervalsAreExcludedFromUpcoming() {
        val rows = listOf(
            pending.copy(startTime = "2030-01-14T12:00:00Z"),
            pending.copy(bookingId = "2", startTime = "invalid"),
            pending.copy(bookingId = "3", endTime = pending.startTime),
            pending.copy(bookingId = "4", status = "APPROVED", startTime = "2030-01-12T11:00:00Z")
        )
        val summary = requireNotNull(dashboardFor("1", rows, emptyList(), now).bookings)
        assertEquals(4, summary.total)
        assertEquals(3, summary.pending)
        assertEquals(0, summary.upcoming)
        assertTrue(summary.nextBookings.isEmpty())
    }

    @Test
    fun emptyDataIsDifferentFromFailedRequests() {
        val empty = dashboardFor("1", emptyList(), emptyList(), now)
        assertEquals(BookingSummary(0, 0, 0, emptyList()), empty.bookings)
        assertEquals(0, empty.availableSpaces)
        assertFalse(empty.loading)
        val failed = dashboardFor("1", null, null, now)
        assertNull(failed.bookings)
        assertNull(failed.availableSpaces)
        assertFalse(failed.loading)
    }

    // Run the real Retrofit converters and paginated repositories against controlled responses.
    private fun dashboard(respond: (String, Int) -> PageResponse<*>): DashboardViewModel {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val url = request.url
            val page = respond(url.encodedPath, url.queryParameter("page")!!.toInt())
            val json = Gson().toJson(ApiResponse(true, "ok", page, null))
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(json.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.test/api/").client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(ApiService::class.java)
        return DashboardViewModel("1", BookingRepository(api), FacilityRepository(api)) { now }
    }

    @Test
    fun incompletePagesAreUnknownWhileSuccessfulEmptyPagesCountAsZero() = runBlocking {
        val incomplete = dashboard { path, _ ->
            if (path == "/api/facilities") PageResponse(emptyList<Facility>(), 1, 100, 2)
            else PageResponse(emptyList<Booking>(), 1, 100, 1)
        }.fetch()
        assertNull(incomplete.bookings)
        assertNull(incomplete.availableSpaces)
        val empty = dashboard { _, _ -> PageResponse(emptyList<Booking>(), 1, 100, 0) }.fetch()
        assertEquals(0, empty.bookings?.total)
        assertEquals(0, empty.availableSpaces)
    }

    @Test
    fun laterPagesContributeToStatsAndRoomLinks() = runBlocking {
        val vm = dashboard { path, page ->
            when (path) {
                "/api/bookings/my" -> {
                    val row = if (page == 1) pending.copy(status = "CANCELLED")
                        else pending.copy(bookingId = "2", facilityId = "2")
                    PageResponse(listOf(row), page, 1, 2)
                }
                "/api/facilities" -> PageResponse(listOf(if (page == 1) room else hall), page, 1, 2)
                else -> error(path)
            }
        }
        val state = vm.fetch()
        val summary = requireNotNull(state.bookings)
        assertEquals(2, summary.total)
        assertEquals(1, summary.upcoming)
        assertEquals(hall.name, summary.nextBookings.single().facility?.name)
        assertEquals(2, state.availableSpaces)
    }

    @Test
    fun roomFailurePreservesRealBookingsAndRetryRestoresDetails() = runBlocking {
        var offline = true
        val vm = dashboard { path, _ ->
            if (path == "/api/bookings/my") PageResponse(listOf(pending), 1, 100, 1)
            else if (offline) throw IOException("offline")
            else PageResponse(listOf(room), 1, 100, 1)
        }
        val state = vm.fetch()
        assertNull(state.availableSpaces)
        val card = requireNotNull(state.bookings).nextBookings.single()
        assertEquals(room.name, card.facilityName)
        assertNull(card.facility)
        offline = false
        assertEquals(room.name, vm.fetch().bookings?.nextBookings?.single()?.facility?.name)
    }

    @Test
    fun reloadAfterCreateAndCancelAndBookingEndpointFailure() = runBlocking {
        var rows: List<Booking>? = emptyList()
        val vm = dashboard { path, _ ->
            if (path == "/api/facilities") PageResponse(listOf(room), 1, 100, 1)
            else {
                val list = rows ?: throw IOException("offline")
                PageResponse(list, 1, 100, list.size)
            }
        }
        assertEquals(0, vm.fetch().bookings?.total)
        rows = listOf(pending)
        assertEquals(1, vm.fetch().bookings?.upcoming)
        rows = listOf(pending.copy(status = "CANCELLED"))
        assertEquals(BookingSummary(1, 0, 0, emptyList()), vm.fetch().bookings)
        rows = null
        val partial = vm.fetch()
        assertNull(partial.bookings)
        assertEquals(1, partial.availableSpaces)
    }
}
