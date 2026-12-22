package com.example.smart_campus.viewmodel

import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.data.repository.FacilityRepository
import com.example.smart_campus.model.dto.ApiResponse
import com.example.smart_campus.model.dto.Availability
import com.example.smart_campus.model.dto.Facility
import com.example.smart_campus.model.dto.OccupiedInterval
import com.example.smart_campus.model.dto.TimeInterval
import com.example.smart_campus.model.network.ApiService
import com.example.smart_campus.ui.theme.screen_user.AppRoute
import com.example.smart_campus.ui.theme.screen_user.SlotState
import com.example.smart_campus.ui.theme.screen_user.dateParam
import com.example.smart_campus.ui.theme.screen_user.daysFromCivil
import com.example.smart_campus.ui.theme.screen_user.epochMsAt
import com.example.smart_campus.ui.theme.screen_user.toRfc3339
import com.google.gson.Gson
import java.io.IOException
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

class RoomSearchTest {
    private val day = daysFromCivil(2026, 12, 24)
    private val search = RoomSearch(day, 540)
    private fun interval(start: Int, end: Int) = TimeInterval(toRfc3339(day, start), toRfc3339(day, end))
    private val room = Availability(
        "1", "2026-12-24", "Asia/Ho_Chi_Minh", "ACTIVE", null, null, true,
        "07:00", "21:00", 120, emptyList(), listOf(interval(420, 1260))
    )

    @Test fun detailsKeepTheFilteredHourInsteadOfDefaultingToOpeningTime() {
        val ready = room.toDayAvailability(day)
        assertEquals(TimeSelection(420, 480), ready.resolveSelection(null))
        assertEquals(TimeSelection(540, 600), ready.resolveSelection(search.selection))
        assertTrue(search.matches(ready))
        assertFalse(search.copy(epochDay = day + 1).matches(ready))
    }

    @Test fun dateOnlyNeedsOneSelectableSlotButAnHourMustFitInFull() {
        val halfHour = room.copy(freeIntervals = listOf(interval(540, 570))).toDayAvailability(day)
        val dateOnly = RoomSearch(day, null)
        assertTrue(dateOnly.matches(halfHour))
        assertFalse(search.matches(halfHour))
        assertFalse(dateOnly.matches(room.copy(freeIntervals = listOf(interval(541, 599))).toDayAvailability(day)))
        assertFalse(search.matches(room.copy(maxDurationMinutes = 30).toDayAvailability(day)))
        assertFalse(RoomSearch(day, 1230).matches(room.toDayAvailability(day)))
    }

    @Test fun occupiedTimeInvalidatesSelectionButKeepsAdjacentHours() {
        for (status in listOf("PENDING", "APPROVED")) {
            val occupied = OccupiedInterval("2026-12-24T02:00:00Z", "2026-12-24T03:00:00Z", status)
            val next = room.copy(
                occupiedIntervals = listOf(occupied),
                freeIntervals = listOf(interval(420, 540), interval(600, 1260))
            ).toDayAvailability(day)
            assertNull(next.resolveSelection(search.selection))
            assertFalse(search.matches(next))
            assertFalse(search.copy(startMinute = 510).matches(next))
            assertTrue(search.copy(startMinute = 480).matches(next))
            assertTrue(search.copy(startMinute = 600).matches(next))
            assertEquals(if (status == "PENDING") SlotState.PENDING else SlotState.APPROVED, next.slots[4])
        }
    }

    @Test fun blockedRoomsStayBlockedEvenWithFreeIntervals() {
        for (data in listOf(room.copy(canBook = false), room.copy(operationalStatus = "UNAVAILABLE"))) {
            val blocked = data.toDayAvailability(day)
            assertFalse(search.matches(blocked))
            assertFalse(RoomSearch(day, null).matches(blocked))
            assertNull(blocked.resolveSelection(search.selection))
        }
    }

    private fun api(respond: (okhttp3.HttpUrl) -> Any): ApiService {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val data = respond(request.url)
            val json = Gson().toJson(ApiResponse(true, "ok", data, null))
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(json.toResponseBody("application/json".toMediaType())).build()
        }.build()
        return Retrofit.Builder().baseUrl("https://example.test/api/").client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(ApiService::class.java)
    }

    private fun viewModel(): FreeRoomsViewModel {
        val api = api { url ->
            if (url.encodedPath != "/api/bookings/availability" || url.queryParameter("date") != room.date) {
                throw IOException("Unexpected request")
            }
            when (url.queryParameter("facilityId")) {
                "1" -> room
                "2" -> room.copy(facilityId = "2", canBook = false)
                "3" -> room.copy(facilityId = "3", date = "2026-12-25")
                "4" -> room.copy(facilityId = "99")
                else -> throw IOException("offline")
            }
        }
        return FreeRoomsViewModel(BookingRepository(api))
    }

    @Test fun partialFailuresDoNotExposeUnverifiedRooms() = runBlocking {
        val ids = listOf("1", "2", "3", "4", "5", "5")
        assertEquals(FreeRoomsState.Ready(setOf("1"), 3), viewModel().check(ids, search))
    }

    @Test fun noMatchesAndNetworkFailureHaveDifferentStates() = runBlocking {
        val vm = viewModel()
        assertEquals(FreeRoomsState.Ready(emptySet()), vm.check(emptyList(), search))
        assertEquals(FreeRoomsState.Ready(emptySet()), vm.check(listOf("2"), search))
        assertTrue(vm.check(listOf("3", "4", "5"), search) is FreeRoomsState.Error)
    }

    @Test fun navigationKeepsDateAndHourOptional() {
        val details = AppRoute.FacilityDetails
        assertEquals("facility_details/1", details.path("1", null))
        assertEquals("facility_details/1?day=$day", details.path("1", RoomSearch(day, null)))
        assertEquals("facility_details/1?day=$day&start=540", details.path("1", search))
    }

    private fun details(
        initial: RoomSearch? = null,
        available: (String) -> Availability
    ): FacilityDetailsViewModel {
        val api = api { url ->
            when (url.encodedPath) {
                "/api/facilities/1" -> Facility("1", "A101", "STUDY_ROOM", "A", 30, null, "ALL", "ACTIVE",
                    createdAt = "", updatedAt = "")
                "/api/bookings/availability" -> available(requireNotNull(url.queryParameter("date")))
                else -> throw IOException("Unexpected request")
            }
        }
        return FacilityDetailsViewModel("1", BookingRepository(api), FacilityRepository(api),
            initialSearch = initial, now = { epochMsAt(day, 22 * 60 + 43) })
    }

    @Test fun afterClosingSelectsFirstBookableDayAndKeepsItOnRefresh() = runBlocking {
        val queried = mutableListOf<String>()
        val vm = details { date ->
            queried.add(date)
            val free = if (date == dateParam(day + 2)) listOf(
                TimeInterval(toRfc3339(day + 2, 480), toRfc3339(day + 2, 510))
            ) else emptyList()
            room.copy(date = date, freeIntervals = free)
        }
        vm.fetchDay()
        assertEquals(day + 2, vm.selectedDay.value)
        assertTrue((vm.availability.value as AvailabilityUiState.Ready).suggestedDate)
        assertEquals(TimeSelection(480, 510), vm.selection.value)
        vm.fetchDay()
        assertEquals(listOf(day, day + 1, day + 2, day + 2).map(::dateParam), queried)
    }

    @Test fun neverMovesAnExplicitDateEvenWhenItIsFull() = runBlocking {
        for (minute in listOf(null, 540)) {
            val queried = mutableListOf<String>()
            val vm = details(RoomSearch(day, minute)) { date ->
                queried.add(date)
                room.copy(date = date, freeIntervals = emptyList())
            }
            vm.fetchDay()
            assertEquals(listOf(room.date), queried)
            assertEquals(day, vm.selectedDay.value)
            assertNull(vm.selection.value)
        }
    }

    @Test fun noAutomaticSearchForRestrictedRoomsOrBeyondTheBookingWindow() = runBlocking {
        for (allowed in listOf(true, false)) {
            val queried = mutableListOf<String>()
            val vm = details { date ->
                queried.add(date)
                room.copy(date = date, canBook = allowed, freeIntervals = emptyList())
            }
            vm.fetchDay()
            assertEquals(if (allowed) vm.days.map(::dateParam) else listOf(room.date), queried)
            assertEquals(day, vm.selectedDay.value)
            assertNull(vm.selection.value)
            assertEquals(!allowed, (vm.availability.value as AvailabilityUiState.Ready).day.blockedReason != null)
        }
    }

    @Test fun invalidScheduleDoesNotInventHoursOrSuggestAnEmptyDay() = runBlocking {
        for (schedule in listOf(
            room.copy(openingTime = ""),
            room.copy(closingTime = "24:90"),
            room.copy(openingTime = "22:00"),
            room.copy(freeIntervals = listOf(TimeInterval("invalid", "invalid"))),
            room.copy(occupiedIntervals = listOf(OccupiedInterval(toRfc3339(day, 540), toRfc3339(day, 600), "APPROVED")))
        )) {
            val vm = details { schedule }
            vm.fetchDay()
            assertTrue(vm.availability.value is AvailabilityUiState.Error)
            assertNull(vm.selection.value)
        }
    }

    @Test fun customHoursAreReadFromTheServer() = runBlocking {
        val vm = details { room.copy(openingTime = "08:30:00", closingTime = "16:30:00",
            freeIntervals = listOf(interval(510, 990))) }
        vm.fetchDay()
        val schedule = (vm.availability.value as AvailabilityUiState.Ready).day
        assertEquals(510, schedule.openMinutes)
        assertEquals(990, schedule.closeMinutes)
        assertEquals(TimeSelection(510, 570), vm.selection.value)
    }

    @Test fun unavailableServerDoesNotLookLikeAFullRoom() = runBlocking {
        val vm = details { date ->
            if (date != room.date) throw IOException("offline")
            room.copy(freeIntervals = emptyList())
        }
        vm.fetchDay()
        assertTrue(vm.availability.value is AvailabilityUiState.Error)
        assertNull(vm.selection.value)
        assertEquals(day, vm.selectedDay.value)
    }

    @Test fun detailsRefreshRoomAndInvalidateOnlyTheConflictingSelection() = runBlocking {
        var facility = Facility("1", "A101", "STUDY_ROOM", "A", 30, null, "ALL", "ACTIVE",
            createdAt = "", updatedAt = "")
        var schedule = room
        val api = api { url ->
            when (url.encodedPath) {
                "/api/facilities/1" -> facility
                "/api/bookings/availability" -> schedule
                else -> throw IOException("Unexpected request")
            }
        }
        val vm = FacilityDetailsViewModel("1", BookingRepository(api), FacilityRepository(api), initialSearch = search)
        vm.fetchDay()
        assertEquals(30, vm.facility.value?.capacity)
        assertEquals(search.selection, vm.selection.value)
        vm.selectEnd(630)
        facility = facility.copy(capacity = 42)
        vm.fetchDay()
        assertEquals(42, vm.facility.value?.capacity)
        assertEquals(TimeSelection(540, 630), vm.selection.value)
        schedule = room.copy(freeIntervals = listOf(interval(420, 600), interval(660, 1260)))
        vm.fetchDay()
        assertNull(vm.selection.value)
        vm.selectStart(660)
        assertEquals(TimeSelection(660, 720), vm.selection.value)
        facility = facility.copy(facilityId = "99")
        vm.fetchDay()
        assertTrue(vm.availability.value is AvailabilityUiState.Error)
        assertNull(vm.selection.value)
    }
}
