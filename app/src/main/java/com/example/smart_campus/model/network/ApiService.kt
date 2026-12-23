package com.example.smart_campus.model.network

import com.example.smart_campus.model.dto.*
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

interface ApiService {

    // ==================== SYSTEM & AUTH ====================

    // Kiểm tra kết nối tới server local (Public)
    @GET("health")
    suspend fun checkHealth(): Response<ApiResponse<Health>>

    // A02: Đăng nhập lấy JWT (Public)
    @POST("auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): Response<ApiResponse<AuthResponse>>

    // Kiểm tra token đã lưu khi mở app
    @GET("auth/me")
    suspend fun getMe(): Response<ApiResponse<User>>

    // ==================== FACILITIES ====================

    // F01: Danh sách, lọc và sắp xếp phòng (sort: "name", "type", "capacity_asc", "capacity_desc")
    @GET("facilities")
    suspend fun getFacilities(
        @Query("type") type: String? = null,
        @Query("operationalStatus") operationalStatus: String? = null,
        @Query("sort") sort: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20
    ): Response<ApiResponse<PageResponse<Facility>>>

    // F02: Xem chi tiết 1 phòng
    @GET("facilities/{facilityId}")
    suspend fun getFacilityDetail(
        @Path("facilityId") facilityId: String
    ): Response<ApiResponse<Facility>>

    @Streaming
    @GET("facilities/{facilityId}/photo")
    suspend fun getFacilityPhoto(
        @Path("facilityId") facilityId: String,
        @Query("version") version: String,
        @Query("size") size: String,
    ): Response<okhttp3.ResponseBody>

    // ==================== BOOKINGS (USER) ====================

    // B01: Xem khung giờ trống/đã đặt theo ngày campus (YYYY-MM-DD)
    @GET("bookings/availability")
    suspend fun getAvailability(
        @Query("facilityId") facilityId: String,
        @Query("date") date: String
    ): Response<ApiResponse<Availability>>

    // B02: Tạo yêu cầu đặt phòng (STUDENT, TEACHER)
    @POST("bookings")
    suspend fun createBooking(
        @Body request: CreateBookingRequest
    ): Response<ApiResponse<Booking>>

    // B03: Lịch đặt của cá nhân (lọc status và date YYYY-MM-DD)
    @GET("bookings/my")
    suspend fun getMyBookings(
        @Query("status") status: String? = null,
        @Query("date") date: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20
    ): Response<ApiResponse<PageResponse<Booking>>>

    // B04: Hủy lịch đặt phòng của cá nhân
    @DELETE("bookings/{bookingId}")
    suspend fun cancelBooking(
        @Path("bookingId") bookingId: String
    ): Response<ApiResponse<Booking>>

    // ==================== NOTIFICATIONS ====================

    // Lấy thông báo phê duyệt / từ chối booking (STUDENT, TEACHER)
    @GET("notifications")
    suspend fun getNotifications(
        @Query("since") since: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20
    ): Response<ApiResponse<PageResponse<Notification>>>

    // ==================== ADMIN ====================

    @GET("admin/users")
    suspend fun getAdminUsers(
        @Query("q") query: String?,
        @Query("role") role: String?,
        @Query("page") page: Int,
        @Query("limit") limit: Int
    ): Response<ApiResponse<PageResponse<User>>>

    // AD01: Xem toàn bộ danh sách yêu cầu đặt phòng
    @GET("admin/bookings")
    suspend fun getAllBookings(
        @Query("status") status: String? = null,
        @Query("facilityId") facilityId: String? = null,
        @Query("userId") userId: String? = null,
        @Query("date") date: String? = null,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20
    ): Response<ApiResponse<PageResponse<Booking>>>

    // AD02: Duyệt (APPROVED) hoặc từ chối (REJECTED) booking
    @PATCH("admin/bookings/{bookingId}/status")
    suspend fun reviewBookingStatus(
        @Path("bookingId") bookingId: String,
        @Body request: ReviewBookingRequest
    ): Response<ApiResponse<Booking>>

    // AD03: Thêm cơ sở vật chất mới
    @POST("admin/facilities")
    suspend fun createFacility(
        @Body request: CreateFacilityRequest
    ): Response<ApiResponse<Facility>>

    // AD04: Cập nhật thông tin hoặc đóng hoạt động phòng
    @PATCH("admin/facilities/{facilityId}")
    suspend fun updateFacility(
        @Path("facilityId") facilityId: String,
        @Body request: RequestBody
    ): Response<ApiResponse<FacilityMutationResponse>>

    // Lối tắt ngừng sử dụng/ẩn phòng (soft-disable, trả về {facility, affectedBookings})
    @DELETE("admin/facilities/{facilityId}")
    suspend fun deactivateFacility(
        @Path("facilityId") facilityId: String
    ): Response<ApiResponse<FacilityMutationResponse>>
}