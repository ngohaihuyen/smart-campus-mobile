package com.example.smart_campus.viewmodel

import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.data.repository.FacilityRepository
import com.example.smart_campus.model.dto.ApiResponse
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.dto.PageResponse
import com.example.smart_campus.model.network.ApiService
import com.example.smart_campus.ui.theme.screen_user.BookingStatusType
import com.example.smart_campus.ui.theme.screen_user.ReservationFilter
import com.example.smart_campus.ui.theme.screen_user.filteredBy
import com.example.smart_campus.ui.theme.screen_user.toReservation
import com.google.gson.Gson
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class MyBookingsTest {
    private val now = Instant.parse("2030-01-15T01:00:00Z").toEpochMilli()
    private val pending = Booking(
        "1", "1", "1", facilityName = "Phòng tự học A101",
        startTime = "2030-01-15T02:00:00Z", endTime = "2030-01-15T03:00:00Z",
        reason = "Học nhóm", status = "PENDING", createdAt = "", updatedAt = ""
    )
    private val approved = pending.copy(bookingId = "2", status = "APPROVED",
        startTime = "2030-01-15T08:30:00+07:00", endTime = "2030-01-15T09:00:00+07:00")
    private val rejected = pending.copy(bookingId = "3", status = "REJECTED", rejectionReason = "Trùng lịch")
    private val cancelled = pending.copy(bookingId = "4", status = "CANCELLED")
    private val bookings = listOf(pending, approved, rejected, cancelled)

    @Test
    fun upcomingMatchesDashboardAndOrdersByStartTime() {
        val items = bookings.map { it.toReservation(null, now) }.filteredBy(ReservationFilter.UPCOMING, "")
        val dashboard = requireNotNull(dashboardFor("1", bookings, null, now).bookings)
        assertEquals(listOf("2", "1"), items.map { it.id })
        assertEquals(dashboard.nextBookings.map { it.id }, items.map { it.id })
        assertEquals("08:30 – 09:00", items.first().timeSlot)
        assertEquals("30m", items.first().duration)
    }

    @Test
    fun eachStatusHasItsOwnFilterAndDetails() {
        val items = bookings.map { it.toReservation(null, now) }
        assertEquals(pending, items.filteredBy(ReservationFilter.PENDING, " a101 ").single().booking)
        assertEquals(approved, items.filteredBy(ReservationFilter.APPROVED, "HỌC NHÓM").single().booking)
        assertEquals(cancelled, items.filteredBy(ReservationFilter.CANCELLED, "").single().booking)
        assertEquals("Trùng lịch", items.filteredBy(ReservationFilter.REJECTED, "").single().booking.rejectionReason)
        assertTrue(items.filteredBy(ReservationFilter.PAST, "").isEmpty())
        assertTrue(items.filteredBy(ReservationFilter.ALL, "B201").isEmpty())
    }

    @Test
    fun ongoingIsNeitherFutureNorPastAndApprovalLocksAtStart() {
        val start = now + 30 * 60_000L
        assertTrue(approved.toReservation(null, start - 1).canCancel)
        val ongoing = approved.toReservation(null, start)
        assertFalse(ongoing.canCancel)
        assertFalse(ongoing.isPast)
        assertNull(ongoing.upcomingStart)
        val ended = start + 30 * 60_000L
        assertTrue(approved.toReservation(null, ended).isPast)
        assertTrue(pending.toReservation(null, ended).canCancel)
    }

    @Test
    fun invalidDataDoesNotFabricatePendingStatusOrEpochDate() {
        val invalid = pending.copy(status = "INVALID", startTime = "bad").toReservation(null, now)
        assertEquals(BookingStatusType.UNKNOWN, invalid.status)
        assertFalse(invalid.canCancel)
        assertEquals("—", invalid.date)
        assertNull(invalid.upcomingStart)
    }

    private fun viewModel(respond: (Request) -> Any): MyBookingsViewModel {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val json = Gson().toJson(ApiResponse(true, "ok", respond(request), null))
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(json.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.test/api/").client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(ApiService::class.java)
        return MyBookingsViewModel("1", BookingRepository(api), FacilityRepository(api)) { now }
    }

    @Test
    fun allPagesAreScopedToCurrentUserEvenWhenRoomsAreOffline() = runBlocking {
        val vm = viewModel { request ->
            if (request.url.encodedPath != "/api/bookings/my") throw IOException()
            val page = request.url.queryParameter("page")!!.toInt()
            val rows = if (page == 1) listOf(pending, approved.copy(userId = "2")) else listOf(pending, rejected)
            PageResponse(rows, page, 2, 4)
        }
        val state = vm.fetch() as MyBookingsUiState.Success
        assertEquals(listOf("1", "3"), state.reservations.map { it.id })
        assertNull(state.reservations.first().facility)
        assertEquals(pending.facilityName, state.reservations.first().facilityName)
    }

    @Test
    fun cancelRequiresServerConfirmationAndSurvivesReload() = runBlocking {
        var row = pending
        val vm = viewModel { request ->
            when (request.method + " " + request.url.encodedPath) {
                "GET /api/bookings/my" -> PageResponse(listOf(row), 1, 100, 1)
                "DELETE /api/bookings/1" -> row.copy(status = "CANCELLED").also { row = it }
                else -> throw IOException()
            }
        }
        assertEquals("CANCELLED", vm.cancelReservation(pending).getOrThrow().status)
        val item = (vm.fetch() as MyBookingsUiState.Success).reservations.single()
        assertEquals(BookingStatusType.CANCELLED, item.status)
        assertFalse(item.canCancel)
        assertNull(item.upcomingStart)
        assertEquals(0, dashboardFor("1", listOf(row), null, now).bookings?.upcoming)
    }

    @Test
    fun ineligibleBookingsNeverIssueDelete() = runBlocking {
        val vm = viewModel { error("Unexpected HTTP call") }
        for (item in listOf(rejected, cancelled, approved.copy(startTime = "2030-01-15T01:00:00Z"),
            pending.copy(userId = "2"))) {
            assertTrue(vm.cancelReservation(item).isFailure)
        }
    }

    @Test
    fun mismatchedResponseAndOfflineAreNotSuccess() = runBlocking {
        for (response in listOf(pending, cancelled, cancelled.copy(bookingId = "1", userId = "2"))) {
            assertTrue(viewModel { response }.cancelReservation(pending).isFailure)
        }
        val offline = viewModel { throw IOException() }
        assertTrue(offline.cancelReservation(approved).isFailure)
        assertTrue(offline.fetch() is MyBookingsUiState.Error)
    }
}
