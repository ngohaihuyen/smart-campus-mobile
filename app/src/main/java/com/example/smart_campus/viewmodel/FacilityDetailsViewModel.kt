package com.example.smart_campus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.smart_campus.data.repository.ApiException
import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.model.dto.Availability
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.theme.screen_user.DEFAULT_CLOSING_MINUTES
import com.example.smart_campus.ui.theme.screen_user.DEFAULT_OPENING_MINUTES
import com.example.smart_campus.ui.theme.screen_user.OccupiedRange
import com.example.smart_campus.ui.theme.screen_user.SlotState
import com.example.smart_campus.ui.theme.screen_user.TimeRange
import com.example.smart_campus.ui.theme.screen_user.dateParam
import com.example.smart_campus.ui.theme.screen_user.defaultEnd
import com.example.smart_campus.ui.theme.screen_user.isEndSelectable
import com.example.smart_campus.ui.theme.screen_user.isStartSelectable
import com.example.smart_campus.ui.theme.screen_user.parseApiTime
import com.example.smart_campus.ui.theme.screen_user.parseClockMinutes
import com.example.smart_campus.ui.theme.screen_user.slotStarts
import com.example.smart_campus.ui.theme.screen_user.slotStates
import com.example.smart_campus.ui.theme.screen_user.toRfc3339
import com.example.smart_campus.ui.theme.screen_user.unavailableLabel
import com.example.smart_campus.ui.theme.screen_user.upcomingDays
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Lịch một ngày của phòng, đã đổi sang dạng màn hình dùng được. */
data class DayAvailability(
    val epochDay: Long,
    val openMinutes: Int,
    val closeMinutes: Int,
    val maxDurationMinutes: Int,
    val slots: List<SlotState>,          // mỗi ô 30 phút từ giờ mở tới giờ đóng cửa
    val free: List<TimeRange>,
    val blockedReason: String?,          // != null: không đặt được phòng này (ngừng hoạt động / chỉ giảng viên)
)

sealed interface AvailabilityUiState {
    data object Loading : AvailabilityUiState
    data class Ready(val day: DayAvailability) : AvailabilityUiState
    data class Error(val message: String) : AvailabilityUiState
}

/** Khung giờ người dùng đang chọn (phút trong ngày). */
data class TimeSelection(val startMinute: Int, val endMinute: Int)

sealed interface BookingResult {
    data class Success(val message: String) : BookingResult
    data class Failure(val message: String) : BookingResult
}

/**
 * Màn chi tiết phòng: View -> ViewModel -> BookingRepository.
 * - Chọn ngày -> B01 lấy khung giờ đã có người giữ -> tô màu thanh thời gian, khóa các giờ đã đặt.
 * - Confirm -> B02 tạo lịch (PENDING). Trùng giờ (409) -> báo lỗi và tải lại lịch.
 */
class FacilityDetailsViewModel(
    private val facilityId: String,
    private val repository: BookingRepository,
    private val onCreated: (Booking) -> Unit = {},
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    val days: List<Long> = upcomingDays(now())

    private val _selectedDay = MutableStateFlow(days.first())
    val selectedDay: StateFlow<Long> = _selectedDay.asStateFlow()

    private val _availability = MutableStateFlow<AvailabilityUiState>(AvailabilityUiState.Loading)
    val availability: StateFlow<AvailabilityUiState> = _availability.asStateFlow()

    private val _selection = MutableStateFlow<TimeSelection?>(null)
    val selection: StateFlow<TimeSelection?> = _selection.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _result = MutableStateFlow<BookingResult?>(null)
    val result: StateFlow<BookingResult?> = _result.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadAvailability()
    }

    fun selectDay(epochDay: Long) {
        if (epochDay == _selectedDay.value) return
        _selectedDay.value = epochDay
        _selection.value = null
        loadAvailability()
    }

    fun loadAvailability() {
        loadJob?.cancel()
        val day = _selectedDay.value
        loadJob = viewModelScope.launch {
            _availability.value = AvailabilityUiState.Loading
            repository.getAvailability(facilityId, dateParam(day)).fold(
                onSuccess = { data ->
                    val dayAvailability = data.toDayAvailability(day)
                    _availability.value = AvailabilityUiState.Ready(dayAvailability)
                    _selection.value = keepOrPickSelection(_selection.value, dayAvailability)
                },
                onFailure = { e ->
                    _availability.value = AvailabilityUiState.Error(e.message ?: "Không tải được lịch của phòng")
                },
            )
        }
    }

    fun selectStart(startMinute: Int) {
        val day = readyDay() ?: return
        if (!isStartSelectable(day.epochDay, startMinute, day.free)) return
        val end = defaultEnd(day.epochDay, startMinute, day.closeMinutes, day.maxDurationMinutes, day.free) ?: return
        _selection.value = TimeSelection(startMinute, end)
    }

    fun selectEnd(endMinute: Int) {
        val day = readyDay() ?: return
        val current = _selection.value ?: return
        if (endMinute - current.startMinute > day.maxDurationMinutes) return
        if (!isEndSelectable(day.epochDay, current.startMinute, endMinute, day.free)) return
        _selection.value = current.copy(endMinute = endMinute)
    }

    fun book(reason: String) {
        if (_isSubmitting.value) return
        val day = readyDay() ?: return
        val selection = _selection.value
        val problem = when {
            day.blockedReason != null -> day.blockedReason
            selection == null -> "Vui lòng chọn khung giờ còn trống"
            reason.isBlank() -> "Vui lòng nhập mục đích sử dụng phòng"
            else -> null
        }
        if (problem != null) {
            _result.value = BookingResult.Failure(problem)
            return
        }
        if (selection == null) return
        viewModelScope.launch {
            _isSubmitting.value = true
            repository.createBooking(
                facilityId = facilityId,
                startTime = toRfc3339(day.epochDay, selection.startMinute),
                endTime = toRfc3339(day.epochDay, selection.endMinute),
                reason = reason.trim(),
            ).fold(
                onSuccess = { created ->
                    if (created.status == "PENDING" && created.facilityId == facilityId) onCreated(created)
                    _result.value = BookingResult.Success("Đã gửi yêu cầu đặt phòng, đang chờ Admin duyệt")
                },
                onFailure = { e ->
                    _result.value = BookingResult.Failure(e.message ?: "Đặt phòng thất bại")
                    // Có người vừa đặt trước: tải lại để khung giờ đó hiện là đã đặt
                    if ((e as? ApiException)?.code == BookingRepository.CONFLICT) loadAvailability()
                },
            )
            _isSubmitting.value = false
        }
    }

    fun onResultShown() {
        _result.value = null
    }

    private fun readyDay(): DayAvailability? = (_availability.value as? AvailabilityUiState.Ready)?.day

    /** Giữ khung giờ đang chọn nếu vẫn còn trống, không thì chọn khung trống đầu tiên. */
    private fun keepOrPickSelection(current: TimeSelection?, day: DayAvailability): TimeSelection? {
        if (day.blockedReason != null) return null
        if (current != null && isEndSelectable(day.epochDay, current.startMinute, current.endMinute, day.free)) {
            return current
        }
        val start = slotStarts(day.openMinutes, day.closeMinutes)
            .firstOrNull { isStartSelectable(day.epochDay, it, day.free) } ?: return null
        val end = defaultEnd(day.epochDay, start, day.closeMinutes, day.maxDurationMinutes, day.free) ?: return null
        return TimeSelection(start, end)
    }

    companion object {
        fun factory(facilityId: String, onCreated: (Booking) -> Unit): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                FacilityDetailsViewModel(facilityId, BookingRepository(RetrofitClient.apiService), onCreated)
            }
        }
    }
}

/** DTO của B01 -> dữ liệu cho thanh thời gian. */
fun Availability.toDayAvailability(epochDay: Long): DayAvailability {
    val open = parseClockMinutes(openingTime) ?: DEFAULT_OPENING_MINUTES
    val close = parseClockMinutes(closingTime) ?: DEFAULT_CLOSING_MINUTES
    val occupied = occupiedIntervals.mapNotNull { o ->
        val start = parseApiTime(o.startTime) ?: return@mapNotNull null
        val end = parseApiTime(o.endTime) ?: return@mapNotNull null
        OccupiedRange(TimeRange(start, end), pending = o.status != "APPROVED")
    }
    val free = freeIntervals.mapNotNull { f ->
        val start = parseApiTime(f.startTime) ?: return@mapNotNull null
        val end = parseApiTime(f.endTime) ?: return@mapNotNull null
        TimeRange(start, end)
    }
    val blockedReason = when {
        operationalStatus != "ACTIVE" -> unavailableLabel(unavailableReason, unavailableNote)
        !canBook -> "Phòng này chỉ dành cho giảng viên"
        else -> null
    }
    // Không đặt được -> không có ô nào "trống" để chọn
    val bookableFree = if (blockedReason == null) free else emptyList()
    return DayAvailability(
        epochDay = epochDay,
        openMinutes = open,
        closeMinutes = close,
        maxDurationMinutes = maxDurationMinutes,
        slots = slotStates(epochDay, open, close, occupied, bookableFree),
        free = bookableFree,
        blockedReason = blockedReason,
    )
}
