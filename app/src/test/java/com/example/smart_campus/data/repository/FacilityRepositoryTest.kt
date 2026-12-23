package com.example.smart_campus.data.repository

import com.example.smart_campus.model.dto.*
import com.example.smart_campus.model.network.ApiService
import okhttp3.RequestBody
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class FacilityRepositoryTest {

    private fun facility(id: Int) = Facility(
        facilityId = id.toString(), name = "Phòng $id", type = "STUDY_ROOM", location = "Tầng 1",
        capacity = 30, accessPolicy = "ALL", operationalStatus = "ACTIVE",
        createdAt = "2030-01-14T01:00:00Z", updatedAt = "2030-01-14T01:00:00Z",
    )

    private fun page(items: List<Facility>, page: Int, total: Int) =
        Response.success(ApiResponse(true, "Thành công", PageResponse(items, page, 100, total), null))

    @Test
    fun `mot trang - tra ve dung danh sach va goi dung tham so`() = runBlocking {
        val api = FakeApi { p -> page((1..5).map(::facility), p, 5) }
        val result = FacilityRepository(api).getAllFacilities()

        assertEquals((1..5).map { it.toString() }, result.getOrThrow().map { it.facilityId })
        assertEquals(listOf(Call("name", 1, 100)), api.calls)
    }

    @Test
    fun `nhieu trang - di het cac trang roi gop lai`() = runBlocking {
        val api = FakeApi { p ->
            if (p == 1) page((1..100).map(::facility), 1, 150) else page((101..150).map(::facility), 2, 150)
        }
        val result = FacilityRepository(api).getAllFacilities().getOrThrow()

        assertEquals(150, result.size)
        assertEquals(listOf(1, 2), api.calls.map { it.page })
    }

    @Test
    fun `danh sach rong - thanh cong voi list rong`() = runBlocking {
        val result = FacilityRepository(FakeApi { p -> page(emptyList(), p, 0) }).getAllFacilities()
        assertEquals(emptyList<Facility>(), result.getOrThrow())
    }

    @Test
    fun failedEnvelopeCannotPopulateTheDirectoryEvenWithHttp200() = runBlocking {
        val api = FakeApi {
            val data = PageResponse(listOf(facility(1)), 1, 100, 1)
            Response.success(ApiResponse(false, "Access denied", data, ApiError("FORBIDDEN")))
        }
        val error = FacilityRepository(api).getAllFacilities().exceptionOrNull() as ApiException
        assertEquals("FORBIDDEN", error.code)
    }

    @Test
    fun missingResultsAreNotAnEmptyDirectory() = runBlocking {
        val api = FakeApi { page(emptyList(), 1, 3) }
        assertTrue(FacilityRepository(api).getAllFacilities().isFailure)
    }

    @Test
    fun `HTTP 401 - lay message va error code tu body loi cua backend`() = runBlocking {
        val body = """{"success":false,"message":"Bạn chưa đăng nhập","data":null,"error":{"code":"UNAUTHORIZED"}}"""
        val api = FakeApi { Response.error(401, body.toResponseBody("application/json".toMediaType())) }
        val error = FacilityRepository(api).getAllFacilities().exceptionOrNull() as ApiException

        assertEquals(401, error.httpCode)
        assertEquals("UNAUTHORIZED", error.code)
        assertEquals("Bạn chưa đăng nhập", error.message)
    }

    @Test
    fun `HTTP 500 khong co body JSON - thong bao chung kem ma HTTP`() = runBlocking {
        val api = FakeApi { Response.error(500, "oops".toResponseBody("text/plain".toMediaType())) }
        val error = FacilityRepository(api).getAllFacilities().exceptionOrNull() as ApiException

        assertEquals(500, error.httpCode)
        assertTrue(error.message!!.contains("500"))
    }

    @Test
    fun `mat ket noi - bao loi ket noi, khong crash`() = runBlocking {
        val api = FakeApi { throw IOException("Failed to connect to /10.0.2.2:3000") }
        val error = FacilityRepository(api).getAllFacilities().exceptionOrNull() as ApiException

        assertNull(error.httpCode)
        assertEquals(CONNECTION_ERROR, error.message)
    }

    // ---------- Fake ApiService: chỉ getFacilities được dùng ----------

    private data class Call(val sort: String?, val page: Int, val limit: Int)

    private class FakeApi(
        private val onGetFacilities: (page: Int) -> Response<ApiResponse<PageResponse<Facility>>>,
    ) : ApiService {
        val calls = mutableListOf<Call>()

        override suspend fun getFacilities(type: String?, operationalStatus: String?, sort: String?, page: Int, limit: Int):
            Response<ApiResponse<PageResponse<Facility>>> {
            calls += Call(sort, page, limit)
            return onGetFacilities(page)
        }

        private fun unused(): Nothing = throw UnsupportedOperationException("không dùng trong test")
        override suspend fun checkHealth(): Response<ApiResponse<Health>> = unused()
        override suspend fun login(request: LoginRequest): Response<ApiResponse<AuthResponse>> = unused()
        override suspend fun getMe(): Response<ApiResponse<User>> = unused()
        override suspend fun getFacilityPhoto(facilityId: String, version: String, size: String):
            Response<okhttp3.ResponseBody> = unused()
        override suspend fun getFacilityDetail(facilityId: String): Response<ApiResponse<Facility>> = unused()
        override suspend fun getAvailability(facilityId: String, date: String): Response<ApiResponse<Availability>> = unused()
        override suspend fun createBooking(request: CreateBookingRequest): Response<ApiResponse<Booking>> = unused()
        override suspend fun getMyBookings(status: String?, date: String?, page: Int, limit: Int):
            Response<ApiResponse<PageResponse<Booking>>> = unused()
        override suspend fun cancelBooking(bookingId: String): Response<ApiResponse<Booking>> = unused()
        override suspend fun getNotifications(since: String?, page: Int, limit: Int):
            Response<ApiResponse<PageResponse<Notification>>> = unused()
        override suspend fun getAdminUsers(query: String?, role: String?, page: Int, limit: Int):
            Response<ApiResponse<PageResponse<User>>> = unused()
        override suspend fun getAllBookings(status: String?, facilityId: String?, userId: String?, date: String?, page: Int, limit: Int):
            Response<ApiResponse<PageResponse<Booking>>> = unused()
        override suspend fun reviewBookingStatus(bookingId: String, request: ReviewBookingRequest): Response<ApiResponse<Booking>> = unused()
        override suspend fun createFacility(request: CreateFacilityRequest): Response<ApiResponse<Facility>> = unused()
        override suspend fun updateFacility(facilityId: String, request: RequestBody):
            Response<ApiResponse<FacilityMutationResponse>> = unused()
        override suspend fun deactivateFacility(facilityId: String): Response<ApiResponse<FacilityMutationResponse>> = unused()
    }
}
