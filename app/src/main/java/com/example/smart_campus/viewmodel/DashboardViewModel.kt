package com.example.smart_campus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.data.repository.FacilityRepository
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.dto.Facility
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.theme.screen_user.UserFacilityUiModel
import com.example.smart_campus.ui.theme.screen_user.campusDay
import com.example.smart_campus.ui.theme.screen_user.campusMinuteOfDay
import com.example.smart_campus.ui.theme.screen_user.clockLabel
import com.example.smart_campus.ui.theme.screen_user.dateShortLabel
import com.example.smart_campus.ui.theme.screen_user.parseApiTime
import com.example.smart_campus.ui.theme.screen_user.toUiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UpcomingBookingUiModel(
    val id: String,
    val facilityName: String,
    val dateTimeText: String,
    val status: String,
    val facility: UserFacilityUiModel?,
)

data class BookingSummary(
    val total: Int,
    val pending: Int,
    val upcoming: Int,
    val nextBookings: List<UpcomingBookingUiModel>,
)

// Null means the corresponding API hasn't returned usable data. Zero is a real count.
data class DashboardUiState(
    val bookings: BookingSummary? = null,
    val availableSpaces: Int? = null,
    val loading: Boolean = true,
)

class DashboardViewModel(
    private val userId: String,
    private val bookings: BookingRepository,
    private val facilities: FacilityRepository,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState = _uiState.asStateFlow()
    private var refreshJob: Job? = null

    // Every return to Home picks up changes from booking, cancellation or admin review.
    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true)
            while (isActive) {
                _uiState.value = fetch()
                delay(60_000L)
            }
        }
    }

    fun pause() {
        refreshJob?.cancel()
    }

    internal suspend fun fetch(): DashboardUiState = withContext(Dispatchers.Default) {
        val rooms = async { facilities.getAllFacilities() }
        val mine = bookings.getMyBookings()
        // Keep the working part of the dashboard if only one endpoint fails.
        dashboardFor(userId, mine.getOrNull(), rooms.await().getOrNull(), now())
    }

    companion object {
        fun factory(userId: String) = viewModelFactory {
            initializer {
                DashboardViewModel(
                    userId,
                    BookingRepository(RetrofitClient.apiService),
                    FacilityRepository(RetrofitClient.apiService),
                )
            }
        }
    }
}

internal fun dashboardFor(
    userId: String,
    bookings: List<Booking>?,
    facilities: List<Facility>?,
    now: Long,
): DashboardUiState {
    val rooms = facilities?.associateBy { it.facilityId }
    val mine = bookings?.filter { it.userId == userId }?.distinctBy { it.bookingId }
    val summary = mine?.let { rows ->
        // B03 is sorted by creation time, not the scheduled start time.
        val upcoming = rows.mapNotNull { booking ->
            if (booking.status != "PENDING" && booking.status != "APPROVED") return@mapNotNull null
            val start = parseApiTime(booking.startTime) ?: return@mapNotNull null
            val end = parseApiTime(booking.endTime) ?: return@mapNotNull null
            if (start <= now || end <= start) return@mapNotNull null
            Triple(start, end, booking)
        }.sortedBy { it.first }

        BookingSummary(
            total = rows.size,
            pending = rows.count { it.status == "PENDING" },
            upcoming = upcoming.size,
            nextBookings = upcoming.take(2).map { (start, end, booking) ->
                val room = rooms?.get(booking.facilityId)?.toUiModel()
                val date = dateShortLabel(campusDay(start))
                val from = clockLabel(campusMinuteOfDay(start))
                val to = clockLabel(campusMinuteOfDay(end))
                UpcomingBookingUiModel(
                    id = booking.bookingId,
                    facilityName = room?.name ?: booking.facilityName?.takeIf { it.isNotBlank() }
                        ?: "Room #${booking.facilityId}",
                    dateTimeText = "$date • $from – $to",
                    status = booking.status,
                    facility = room,
                )
            },
        )
    }
    return DashboardUiState(
        bookings = summary,
        // Same definition as the Facilities tab's default Available Today filter.
        availableSpaces = rooms?.values?.count { it.operationalStatus == "ACTIVE" },
        loading = false,
    )
}
