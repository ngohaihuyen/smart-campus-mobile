package com.example.smart_campus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.data.repository.FacilityRepository
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.Request
import com.example.smart_campus.ui.theme.screen_user.UserReservationUiModel
import com.example.smart_campus.ui.theme.screen_user.canCancelAt
import com.example.smart_campus.ui.theme.screen_user.toReservation
import com.example.smart_campus.ui.theme.screen_user.toUiModel
import com.example.smart_campus.ui.userMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface MyBookingsUiState {
    data object Loading : MyBookingsUiState
    data class Success(val reservations: List<UserReservationUiModel>) : MyBookingsUiState
    data class Error(val message: String) : MyBookingsUiState
}

class MyBookingsViewModel(
    private val userId: String,
    private val bookingRepository: BookingRepository,
    private val facilityRepository: FacilityRepository,
    private val onCancelled: (Booking) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val _uiState = MutableStateFlow<MyBookingsUiState>(MyBookingsUiState.Loading)
    val uiState = _uiState.asStateFlow()
    private val _cancellingId = MutableStateFlow<String?>(null)
    val cancellingId = _cancellingId.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private var loadJob: Job? = null

    fun load() {
        if (_cancellingId.value != null || loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            if (_uiState.value !is MyBookingsUiState.Success) _uiState.value = MyBookingsUiState.Loading
            _uiState.value = fetch()
        }
    }

    internal suspend fun fetch(): MyBookingsUiState = withContext(Dispatchers.Default) {
        val rooms = async { facilityRepository.getAllFacilities() }
        val bookings = bookingRepository.getMyBookings()
        // B03 includes the room name even if the facilities service is unavailable.
        val facilities = rooms.await().getOrNull().orEmpty().associate { it.facilityId to it.toUiModel() }
        bookings.fold(
            onSuccess = { list ->
                val timestamp = now()
                val mine = list.filter { it.userId == userId }.distinctBy { it.bookingId }
                MyBookingsUiState.Success(mine.map { it.toReservation(facilities[it.facilityId], timestamp) })
            },
            onFailure = { MyBookingsUiState.Error(it.userMessage(Request.BOOKINGS)) }
        )
    }

    fun cancel(id: String) {
        if (_cancellingId.value != null) return
        val current = _uiState.value as? MyBookingsUiState.Success ?: return
        val target = current.reservations.find { it.id == id } ?: return
        // An older in-flight GET must never overwrite the result of DELETE.
        loadJob?.cancel()
        _cancellingId.value = id
        viewModelScope.launch {
            val result = cancelReservation(target.booking)
            _cancellingId.value = null
            result.fold(
                onSuccess = { updated ->
                    onCancelled(updated)
                    val timestamp = now()
                    _uiState.value = MyBookingsUiState.Success(current.reservations.map {
                        val booking = if (it.id == id) updated else it.booking
                        booking.toReservation(it.facility, timestamp)
                    })
                    _message.value = "Cancelled booking for ${target.facilityName}"
                },
                onFailure = {
                    _message.value = it.userMessage(Request.CANCEL)
                    load() // An admin may have reviewed the request while the dialog was open.
                }
            )
        }
    }

    internal suspend fun cancelReservation(booking: Booking): Result<Booking> {
        if (booking.userId != userId || !booking.canCancelAt(now())) {
            return Result.failure(IllegalStateException("Lịch đặt này không thể hủy"))
        }
        return bookingRepository.cancelBooking(booking.bookingId).mapCatching { updated ->
            check(updated.userId == userId && updated.bookingId == booking.bookingId && updated.status == "CANCELLED") {
                "Máy chủ chưa xác nhận hủy lịch đặt"
            }
            updated
        }
    }

    fun onMessageShown() {
        _message.value = null
    }

    companion object {
        fun factory(userId: String, onCancelled: (Booking) -> Unit) = viewModelFactory {
            initializer {
                MyBookingsViewModel(
                    userId,
                    BookingRepository(RetrofitClient.apiService),
                    FacilityRepository(RetrofitClient.apiService),
                    onCancelled,
                )
            }
        }
    }
}
