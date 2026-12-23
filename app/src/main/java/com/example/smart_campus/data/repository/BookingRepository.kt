package com.example.smart_campus.data.repository

import com.example.smart_campus.model.dto.ApiResponse
import com.example.smart_campus.model.dto.Availability
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.dto.CreateBookingRequest
import com.example.smart_campus.model.dto.isExpectedPage
import com.example.smart_campus.model.network.ApiService
import com.example.smart_campus.model.network.RetrofitClient
import com.google.gson.JsonParseException
import java.io.IOException
import retrofit2.Response

/**
 * Đặt / hủy lịch với backend (docs/REST_API.md):
 * - B01 GET    /api/bookings/availability  khung giờ đã có người giữ (PENDING/APPROVED) + khung còn trống
 * - B02 POST   /api/bookings               tạo yêu cầu đặt phòng (PENDING, chờ Admin duyệt)
 * - B03 GET    /api/bookings/my            lịch đặt của tôi
 * - B04 DELETE /api/bookings/{id}          hủy lịch (status -> CANCELLED, khung giờ được trả lại)
 * Backend tự chặn đặt trùng giờ: 409 BOOKING_CONFLICT.
 */
class BookingRepository(private val api: ApiService) {

    /** [date] = ngày campus "YYYY-MM-DD". */
    suspend fun getAvailability(facilityId: String, date: String): Result<Availability> =
        call { api.getAvailability(facilityId, date) }

    /** [startTime], [endTime] = RFC 3339 có giây + múi giờ, VD "2026-12-20T09:00:00+07:00". */
    suspend fun createBooking(facilityId: String, startTime: String, endTime: String, reason: String): Result<Booking> =
        call { api.createBooking(CreateBookingRequest(facilityId, startTime, endTime, reason)) }

    /** Toàn bộ lịch đặt của tôi (mới nhất trước); backend trả tối đa 100 mỗi trang nên đi hết các trang. */
    suspend fun getMyBookings(): Result<List<Booking>> {
        val all = mutableListOf<Booking>()
        var page = 1
        while (true) {
            val pageData = call { api.getMyBookings(page = page, limit = PAGE_SIZE) }
                .getOrElse { return Result.failure(it) }
            if (!pageData.isExpectedPage(page, all.size)) {
                return Result.failure(ApiException(null, null, "Invalid booking page. Please refresh."))
            }
            all += pageData.items
            if (all.size == pageData.total) break
            page++
        }
        return Result.success(all)
    }

    suspend fun cancelBooking(bookingId: String): Result<Booking> =
        call { api.cancelBooking(bookingId) }

    /** Gọi API, bóc `data` khi thành công; lỗi -> [ApiException] với message của backend. */
    private suspend fun <T> call(request: suspend () -> Response<ApiResponse<T>>): Result<T> {
        return try {
            val response = request()
            val data = response.body()?.takeIf { it.success }?.data
            if (response.isSuccessful && data != null) {
                Result.success(data)
            } else {
                // HTTP lỗi: body nằm trong errorBody(), dạng { success:false, message, error:{code, conflicts?} }
                val error = if (response.isSuccessful) response.body() else RetrofitClient.parseError(response)
                val message = error?.message?.takeIf { it.isNotBlank() } ?: "Lỗi máy chủ (HTTP ${response.code()})"
                Result.failure(ApiException(response.code(), error?.error?.code, message))
            }
        } catch (e: IOException) {
            Result.failure(ApiException(null, null, FacilityRepository.CONNECTION_ERROR, e))
        } catch (e: JsonParseException) {
            Result.failure(ApiException(null, null, "Dữ liệu server trả về không đúng định dạng"))
        }
    }

    companion object {
        const val PAGE_SIZE = 100 // giới hạn tối đa của backend
        const val CONFLICT = "BOOKING_CONFLICT"
    }
}
