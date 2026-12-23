package com.example.smart_campus.data.repository

import com.example.smart_campus.model.dto.Availability
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.dto.CreateBookingRequest
import com.example.smart_campus.model.network.ApiService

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
        apiResult { api.getAvailability(facilityId, date).checked() }

    /** [startTime], [endTime] = RFC 3339 có giây + múi giờ, VD "2026-12-20T09:00:00+07:00". */
    suspend fun createBooking(facilityId: String, startTime: String, endTime: String, reason: String): Result<Booking> =
        apiResult { api.createBooking(CreateBookingRequest(facilityId, startTime, endTime, reason)).checked() }

    /** Toàn bộ lịch đặt của tôi (mới nhất trước); backend trả tối đa 100 mỗi trang nên đi hết các trang. */
    suspend fun getMyBookings(): Result<List<Booking>> = apiResult {
        allPages("Invalid booking page. Please refresh.") { page ->
            api.getMyBookings(page = page, limit = PAGE_SIZE).checked()
        }
    }

    suspend fun cancelBooking(bookingId: String): Result<Booking> =
        apiResult { api.cancelBooking(bookingId).checked() }

    companion object {
        const val CONFLICT = "BOOKING_CONFLICT"
    }
}
