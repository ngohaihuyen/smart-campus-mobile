package com.example.smart_campus.ui.admin

import com.example.smart_campus.data.repository.AdminRepository
import com.example.smart_campus.data.repository.ApiException
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.dto.*
import com.example.smart_campus.model.network.ApiService
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class AdminIntegrationTest {
    private val created = "2026-12-21T15:04:00Z"
    private val room = Facility(
        "9007199254740993", "Phòng tự học A101", "STUDY_ROOM", "A", 30, "Quiet",
        "ALL", "ACTIVE", createdAt = created, updatedAt = created
    )
    private val pending = Booking(
        "1", "7", room.facilityId, "Nguyễn An", room.name,
        "2026-12-24T00:00:00Z", "2026-12-24T01:00:00Z", "Study", "PENDING",
        createdAt = created, updatedAt = created
    )

    private fun repository(handle: (Request) -> Any): AdminRepository {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val result = handle(request)
            val error = result as? ApiError
            val json = Gson().toJson(ApiResponse(error == null, "test", if (error == null) result else null, error))
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(if (error == null) 200 else 409).message("test")
                .body(json.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.test/api/").client(client)
            .addConverterFactory(GsonConverterFactory.create()).build().create(ApiService::class.java)
        return AdminRepository(api)
    }

    private fun Request.json() = JsonParser.parseString(Buffer().apply { body!!.writeTo(this) }.readUtf8()).asJsonObject

    @Test fun accountDirectoryPaginatesAndSearchesWithoutLoadingBookings() = runBlocking {
        val profile = User("9007199254740993", "Nguyễn An", "an+lab@example.test", "STUDENT", created)
        val repo = repository { req ->
            assertEquals("/api/admin/users", req.url.encodedPath)
            assertEquals("GET", req.method)
            assertEquals("an+lab@example.test", req.url.queryParameter("q"))
            assertEquals("STUDENT", req.url.queryParameter("role"))
            assertEquals("2", req.url.queryParameter("page"))
            assertEquals("20", req.url.queryParameter("limit"))
            PageResponse(listOf(profile), 2, 20, 21)
        }
        val result = repo.accounts("  an+lab@example.test ", Role.STUDENT, 2)
        assertEquals(21, result.total)
        assertEquals(profile, result.items.single())
    }

    @Test fun accountDirectorySupportsEmptyResultsAndRejectsWrongPage() = runBlocking {
        val repo = repository { req ->
            assertNull(req.url.queryParameter("q"))
            assertNull(req.url.queryParameter("role"))
            PageResponse(emptyList<User>(), 1, 20, 0)
        }
        assertTrue(repo.accounts("  ", null, 1).items.isEmpty())
        assertTrue(runCatching { repo.accounts("", null, 2) }.isFailure)
        assertTrue(runCatching { repo.accounts("", Role.UNKNOWN, 1) }.isFailure)
    }

    @Test fun allPagesKeepIdsAndCampusTimes() = runBlocking {
        val repo = repository { req ->
            val page = req.url.queryParameter("page")!!.toInt()
            when (req.url.encodedPath) {
                "/api/admin/bookings" -> PageResponse(listOf(pending.copy(bookingId = page.toString())), page, 1, 2)
                "/api/facilities" -> PageResponse(listOf(room.copy(facilityId = if (page == 1) room.facilityId else "2")), page, 1, 2)
                else -> error("Unexpected URL")
            }
        }
        val state = AdminSnapshot(repo.load())
        assertEquals(listOf("1", "2"), state.bookings.map { it.id })
        assertEquals(listOf(room.facilityId, "2"), state.facilities.map { it.id })
        with(state.bookings.first()) {
            assertEquals("Nguyễn An", requester)
            assertEquals("07:00", startTime)
            assertEquals("08:00", endTime)
            assertEquals("24 Dec 2026", date)
            assertEquals("21 Dec 2026 · 22:04", submitted)
        }
    }

    @Test fun reviewSendsOnlyAllowedFieldsAndValidatesBeforeSending() = runBlocking {
        val requests = mutableListOf<Request>()
        val repo = repository {
            requests += it
            pending.copy(status = it.json()["status"].asString)
        }
        assertTrue(runCatching { repo.review("1", "  ") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { repo.review("1", "a".repeat(501)) }.exceptionOrNull() is IllegalArgumentException)
        assertEquals("APPROVED", repo.review("1", null).status)
        assertEquals("REJECTED", repo.review("1", "  Trùng lịch  ").status)
        assertEquals(2, requests.size)
        assertEquals("PATCH", requests.first().method)
        assertEquals("/api/admin/bookings/1/status", requests.first().url.encodedPath)
        assertFalse(requests.first().json().has("rejectionReason"))
        assertEquals("Trùng lịch", requests.last().json()["rejectionReason"].asString)
    }

    @Test fun conflictIsNotPresentedAsSuccess() = runBlocking {
        val repo = repository { ApiError("BOOKING_ALREADY_PROCESSED") }
        val ex = runCatching { repo.review("1", null) }.exceptionOrNull() as ApiException
        assertEquals(409, ex.httpCode)
        assertEquals("BOOKING_ALREADY_PROCESSED", ex.code)
    }

    @Test fun roomClosePreservesAffectedBookingsAndReopenClearsNullableFieldsOnly() = runBlocking {
        val closed = room.copy(operationalStatus = "UNAVAILABLE", unavailableReason = "MAINTENANCE")
        val requests = mutableListOf<Request>()
        val repo = repository {
            requests += it
            when (it.method) {
                "POST" -> room
                "DELETE" -> FacilityMutationResponse(closed, listOf(pending))
                else -> FacilityMutationResponse(room.copy(description = null), emptyList())
            }
        }
        val saved = repo.save(null, room.adminRow().request())
        val result = repo.deactivate(saved.facility.facilityId)
        assertEquals(listOf(pending), result.affectedBookings)
        repo.save(result.facility, room.adminRow().copy(description = "").request())
        assertEquals(listOf("POST", "DELETE", "PATCH"), requests.map { it.method })
        assertEquals("/api/admin/facilities/${room.facilityId}", requests.last().url.encodedPath)
        val patch = requests.last().json()
        assertEquals("ACTIVE", patch["operationalStatus"].asString)
        for (key in listOf("unavailableReason", "unavailableNote", "description")) assertTrue(patch[key].isJsonNull)
        assertFalse(patch.has("name"))
        assertFalse(patch.has("capacity"))
    }

    @Test fun doubleTapOnlySendsOneReviewAndConflictRefreshesQueue() = runBlocking {
        val writes = AtomicInteger()
        val repo = repository { req ->
            when {
                req.method == "PATCH" -> {
                    writes.incrementAndGet()
                    ApiError("BOOKING_ALREADY_PROCESSED")
                }
                req.url.encodedPath.endsWith("/facilities") -> PageResponse(listOf(room), 1, 100, 1)
                else -> {
                    val row = if (writes.get() == 0) pending else pending.copy(status = "CANCELLED", cancelledAt = created)
                    PageResponse(listOf(row), 1, 100, 1)
                }
            }
        }
        val store = AdminStore(repo, this)
        store.refresh()
        withTimeout(5000) { while (store.snapshot == null) yield() }
        repeat(2) { store.review("1", null) { fail("Unconfirmed review") } }
        withTimeout(5000) { while (store.snapshot?.bookings?.first()?.status != BookingStatus.CANCELLED) yield() }
        assertEquals(1, writes.get())
        assertNotNull(store.notice)
        assertFalse(store.saving)
    }
}
