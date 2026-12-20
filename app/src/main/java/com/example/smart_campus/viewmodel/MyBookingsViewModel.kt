package com.example.smart_campus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.data.repository.FacilityRepository
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.theme.screen_user.BookingStatusType
import com.example.smart_campus.ui.theme.screen_user.UserFacilityUiModel
import com.example.smart_campus.ui.theme.screen_user.UserReservationUiModel
import com.example.smart_campus.ui.theme.screen_user.campusDay
import com.example.smart_campus.ui.theme.screen_user.campusMinuteOfDay
import com.example.smart_campus.ui.theme.screen_user.clockLabel
import com.example.smart_campus.ui.theme.screen_user.dateShortLabel
import com.example.smart_campus.ui.theme.screen_user.durationLabel
import com.example.smart_campus.ui.theme.screen_user.parseApiTime
import com.example.smart_campus.ui.theme.screen_user.toUiModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface MyBookingsUiState {
    data object Loading : MyBookingsUiState
    data class Success(val reservations: List<UserReservationUiModel>) : MyBookingsUiState
    data class Error(val message: String) : MyBookingsUiState
}

/**
 * Tab My Bookings: B03 lấy lịch đặt của tôi, B04 hủy lịch.
 * Hủy xong khung giờ đó được trả lại (backend chỉ tính PENDING / APPROVED là đã giữ chỗ).
 */
class MyBookingsViewModel(
    private val bookingRepository: BookingRepository,
    private val facilityRepository: FacilityRepository,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    private val _uiState = MutableStateFlow<MyBookingsUiState>(MyBookingsUiState.Loading)
    val uiState: StateFlow<MyBookingsUiState> = _uiState.asStateFlow()

    /** Lịch đang được hủy (để làm mờ nút Cancel). */
    private val _cancellingId = MutableStateFlow<String?>(null)
    val cancellingId: StateFlow<String?> = _cancellingId.asStateFlow()

    /** Thông báo một lần (Toast). */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    // facilityId -> phòng, để hiện loại phòng và mở lại màn chi tiết
    private var facilities: Map<String, UserFacilityUiModel> = emptyMap()
    private var loadJob: Job? = null

    /** Gọi mỗi lần mở tab để thấy trạng thái mới nhất (Admin có thể vừa duyệt / từ chối). */
    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            // Đang có danh sách thì giữ nguyên trên màn hình trong lúc tải lại
            if (_uiState.value !is MyBookingsUiState.Success) _uiState.value = MyBookingsUiState.Loading
            val facilitiesJob = if (facilities.isEmpty()) async { facilityRepository.getAllFacilities() } else null
            val bookings = bookingRepository.getMyBookings()
            // Không lấy được danh sách phòng thì vẫn hiện lịch đặt, chỉ thiếu nhãn loại phòng
            facilitiesJob?.await()?.onSuccess { list -> facilities = list.associate { it.facilityId to it.toUiModel() } }
            _uiState.value = bookings.fold(
                onSuccess = { list -> MyBookingsUiState.Success(list.map { it.toReservation() }) },
                onFailure = { e -> MyBookingsUiState.Error(e.message ?: "Không tải được lịch đặt") },
            )
        }
    }

    fun cancel(reservation: UserReservationUiModel) {
        if (_cancellingId.value != null) return
        viewModelScope.launch {
            _cancellingId.value = reservation.id
            bookingRepository.cancelBooking(reservation.id).fold(
                onSuccess = { updated ->
                    _message.value = "Đã hủy lịch đặt ${reservation.facilityName}"
                    val current = _uiState.value
                    if (current is MyBookingsUiState.Success) {
                        _uiState.value = MyBookingsUiState.Success(
                            current.reservations.map { if (it.id == updated.bookingId) updated.toReservation() else it }
                        )
                    }
                },
                onFailure = { e ->
                    _message.value = e.message ?: "Hủy lịch thất bại"
                    load() // trạng thái có thể đã đổi (VD: Admin vừa từ chối)
                },
            )
            _cancellingId.value = null
        }
    }

    fun onMessageShown() {
        _message.value = null
    }

    /** Phòng của một lịch đặt (để mở màn chi tiết). */
    fun facilityFor(facilityId: String): UserFacilityUiModel? = facilities[facilityId]

    private fun Booking.toReservation(): UserReservationUiModel {
        val start = parseApiTime(startTime) ?: 0L
        val end = parseApiTime(endTime) ?: start
        val nowMs = now()
        val statusType = BookingStatusType.entries.firstOrNull { it.name == status } ?: BookingStatusType.PENDING
        return UserReservationUiModel(
            id = bookingId,
            facilityId = facilityId,
            facilityName = facilityName ?: facilities[facilityId]?.name ?: "Phòng #$facilityId",
            category = facilities[facilityId]?.category.orEmpty(),
            date = dateShortLabel(campusDay(start)),
            timeSlot = "${clockLabel(campusMinuteOfDay(start))} – ${clockLabel(campusMinuteOfDay(end))}",
            duration = durationLabel(((end - start) / 60_000L).toInt()),
            status = statusType,
            isUpcoming = end > nowMs,
            // Giống backend B04: PENDING luôn hủy được, APPROVED chỉ trước giờ bắt đầu
            canCancel = statusType == BookingStatusType.PENDING ||
                (statusType == BookingStatusType.APPROVED && start > nowMs),
        )
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                MyBookingsViewModel(
                    bookingRepository = BookingRepository(RetrofitClient.apiService),
                    facilityRepository = FacilityRepository(RetrofitClient.apiService),
                )
            }
        }
    }
}
