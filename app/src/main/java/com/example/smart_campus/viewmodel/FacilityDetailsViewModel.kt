package com.example.smart_campus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.smart_campus.data.repository.ApiException
import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.data.repository.FacilityRepository
import com.example.smart_campus.model.dto.Availability
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.Request
import com.example.smart_campus.ui.theme.screen_user.OccupiedRange
import com.example.smart_campus.ui.theme.screen_user.SlotState
import com.example.smart_campus.ui.theme.screen_user.TimeRange
import com.example.smart_campus.ui.theme.screen_user.UserFacilityUiModel
import com.example.smart_campus.ui.theme.screen_user.dateParam
import com.example.smart_campus.ui.theme.screen_user.defaultEnd
import com.example.smart_campus.ui.theme.screen_user.endOptions
import com.example.smart_campus.ui.theme.screen_user.epochMsAt
import com.example.smart_campus.ui.theme.screen_user.isEndSelectable
import com.example.smart_campus.ui.theme.screen_user.isStartSelectable
import com.example.smart_campus.ui.theme.screen_user.parseApiTime
import com.example.smart_campus.ui.theme.screen_user.parseClockMinutes
import com.example.smart_campus.ui.theme.screen_user.slotStarts
import com.example.smart_campus.ui.theme.screen_user.slotStates
import com.example.smart_campus.ui.theme.screen_user.toRfc3339
import com.example.smart_campus.ui.theme.screen_user.toUiModel
import com.example.smart_campus.ui.theme.screen_user.unavailableLabel
import com.example.smart_campus.ui.theme.screen_user.upcomingDays
import com.example.smart_campus.ui.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
    data class Ready(val day: DayAvailability, val suggestedDate: Boolean = false) : AvailabilityUiState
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
    private val rooms: FacilityRepository,
    private val onCreated: (Booking) -> Unit = {},
    initialSearch: RoomSearch? = null,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    val days: List<Long> get() = upcomingDays(now())

    private val _facility = MutableStateFlow<UserFacilityUiModel?>(null)
    val facility = _facility.asStateFlow()

    private val _selectedDay = MutableStateFlow(initialSearch?.epochDay ?: days.first())
    // Only suggest a different date when opening without a date filter.
    private var findFirstDay = initialSearch == null
    private var requested = initialSearch?.selection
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

    fun selectDay(epochDay: Long) {
        if (_isSubmitting.value || epochDay !in days || (epochDay == _selectedDay.value && !findFirstDay)) return
        findFirstDay = false
        _selectedDay.value = epochDay
        requested = null
        _selection.value = null
        loadAvailability(refreshRoom = _availability.value is AvailabilityUiState.Error)
    }

    fun refresh() {
        if (_isSubmitting.value || loadJob?.isActive == true) return
        val options = days
        if (_selectedDay.value !in options) {
            _selectedDay.value = options.first()
            findFirstDay = true
            requested = null
            _selection.value = null
        }
        loadAvailability(refreshRoom = true)
    }

    private fun loadAvailability(refreshRoom: Boolean = false) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { fetchDay(refreshRoom) }
    }

    private suspend fun schedule(day: Long): Result<DayAvailability> =
        repository.getAvailability(facilityId, dateParam(day)).mapCatching { it.checkedDay(facilityId, day) }

    // Check days in order. Never infer availability from operating hours or skip an API error.
    private suspend fun firstAvailable(initial: DayAvailability): Result<DayAvailability> {
        if (initial.blockedReason != null || initial.firstSelection() != null) return Result.success(initial)
        for (day in days) {
            if (day <= initial.epochDay) continue
            val next = schedule(day).getOrElse { return Result.failure(it) }
            if (next.blockedReason != null) return schedule(initial.epochDay)
            if (next.firstSelection() != null) return Result.success(next)
        }
        return Result.success(initial)
    }

    internal suspend fun fetchDay(refreshRoom: Boolean = true) = coroutineScope {
        val day = _selectedDay.value
        if (readyDay()?.epochDay != day) _availability.value = AvailabilityUiState.Loading
        val roomRequest = if (refreshRoom || _facility.value == null) {
            async { rooms.getFacility(facilityId).mapCatching { it.toUiModel() } }
        } else null
        val availability = schedule(day)
        roomRequest?.await()?.fold(
            onSuccess = { _facility.value = it },
            onFailure = {
                _selection.value = null
                _availability.value = AvailabilityUiState.Error(it.userMessage(Request.DETAILS))
                return@coroutineScope
            }
        )
        val initial = availability.getOrNull()
        val resolved = if (findFirstDay && initial != null) firstAvailable(initial) else availability
        resolved.fold(
            onSuccess = { next ->
                val suggested = next.epochDay != day ||
                    (_availability.value as? AvailabilityUiState.Ready)?.suggestedDate == true
                findFirstDay = false
                _selectedDay.value = next.epochDay
                val selected = next.resolveSelection(requested)
                if (requested == null) requested = selected
                _selection.value = selected
                _availability.value = AvailabilityUiState.Ready(next, suggested)
            },
            onFailure = { e ->
                _selection.value = null
                _availability.value = AvailabilityUiState.Error(e.userMessage(Request.SCHEDULE))
            },
        )
    }

    fun selectStart(startMinute: Int) {
        if (_isSubmitting.value) return
        val day = readyDay() ?: return
        if (!isStartSelectable(day.epochDay, startMinute, day.free)) return
        val end = defaultEnd(day.epochDay, startMinute, day.closeMinutes, day.maxDurationMinutes, day.free) ?: return
        requested = TimeSelection(startMinute, end)
        _selection.value = requested
    }

    fun selectEnd(endMinute: Int) {
        if (_isSubmitting.value) return
        val day = readyDay() ?: return
        val current = _selection.value ?: return
        if (endMinute - current.startMinute > day.maxDurationMinutes) return
        if (!isEndSelectable(day.epochDay, current.startMinute, endMinute, day.free)) return
        requested = current.copy(endMinute = endMinute)
        _selection.value = requested
    }

    fun book(reason: String) {
        if (_isSubmitting.value) return
        val day = readyDay() ?: return
        val selection = _selection.value
        val problem = when {
            day.blockedReason != null -> day.blockedReason
            selection == null -> "Select an available time."
            !day.allows(selection) || epochMsAt(day.epochDay, selection.startMinute) <= now() ->
                "The schedule changed. Choose an available time."
            reason.trim().length > 500 -> "Use up to 500 characters."
            reason.isBlank() -> "Enter a purpose for your booking."
            else -> null
        }
        if (problem != null) {
            if (selection != null && epochMsAt(day.epochDay, selection.startMinute) <= now()) loadAvailability()
            _result.value = BookingResult.Failure(problem)
            return
        }
        if (selection == null) return
        loadJob?.cancel()
        _isSubmitting.value = true
        viewModelScope.launch {
            repository.createBooking(
                facilityId = facilityId,
                startTime = toRfc3339(day.epochDay, selection.startMinute),
                endTime = toRfc3339(day.epochDay, selection.endMinute),
                reason = reason.trim(),
            ).fold(
                onSuccess = { created ->
                    if (!created.bookingId.isNullOrBlank() && created.status == "PENDING" && created.facilityId == facilityId &&
                        parseApiTime(created.startTime) == epochMsAt(day.epochDay, selection.startMinute) &&
                        parseApiTime(created.endTime) == epochMsAt(day.epochDay, selection.endMinute)) {
                        onCreated(created)
                        _result.value = BookingResult.Success("Request sent. Waiting for approval.")
                    } else {
                        _result.value = BookingResult.Failure(Request.BOOK.fallback)
                        loadAvailability()
                    }
                },
                onFailure = { e ->
                    _result.value = BookingResult.Failure(e.userMessage(Request.BOOK))
                    // Có người vừa đặt trước: tải lại để khung giờ đó hiện là đã đặt
                    if (e is ApiException && (e.httpCode == 403 || e.httpCode == 409 || e.code == "INVALID_BOOKING_TIME")) {
                        loadAvailability(refreshRoom = true)
                    }
                },
            )
            _isSubmitting.value = false
        }
    }

    fun onResultShown() {
        _result.value = null
    }

    private fun readyDay(): DayAvailability? = (_availability.value as? AvailabilityUiState.Ready)?.day

    companion object {
        fun factory(facilityId: String, onCreated: (Booking) -> Unit, search: RoomSearch?): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val api = RetrofitClient.apiService
                FacilityDetailsViewModel(facilityId, BookingRepository(api), FacilityRepository(api), onCreated, search)
            }
        }
    }
}

internal fun DayAvailability.allows(selection: TimeSelection): Boolean =
    blockedReason == null && selection.startMinute in slotStarts(openMinutes, closeMinutes) &&
        selection.endMinute in endOptions(selection.startMinute, closeMinutes, maxDurationMinutes) &&
        isEndSelectable(epochDay, selection.startMinute, selection.endMinute, free)

// A requested slot that became occupied must be reselected explicitly.
internal fun DayAvailability.resolveSelection(requested: TimeSelection?): TimeSelection? =
    if (requested == null) firstSelection() else requested.takeIf(::allows)

internal fun DayAvailability.firstSelection(): TimeSelection? {
    if (blockedReason != null) return null
    val start = slotStarts(openMinutes, closeMinutes).firstOrNull { isStartSelectable(epochDay, it, free) } ?: return null
    val end = defaultEnd(epochDay, start, closeMinutes, maxDurationMinutes, free) ?: return null
    return TimeSelection(start, end)
}

internal fun Availability.checkedDay(id: String, day: Long): DayAvailability {
    require(facilityId == id && date == dateParam(day)) { "Unexpected room or date. Please refresh." }
    return toDayAvailability(day)
}

/** DTO của B01 -> dữ liệu cho thanh thời gian. */
fun Availability.toDayAvailability(epochDay: Long): DayAvailability {
    val invalidSchedule = "Invalid room schedule. Please refresh."
    val open = parseClockMinutes(openingTime)
    val close = parseClockMinutes(closingTime)
    require(open != null && close != null && open < close && maxDurationMinutes > 0) { invalidSchedule }

    fun range(startTime: String?, endTime: String?): TimeRange {
        val start = parseApiTime(startTime)
        val end = parseApiTime(endTime)
        require(start != null && end != null && start < end) { invalidSchedule }
        return TimeRange(start, end)
    }

    val occupied = occupiedIntervals.map { interval ->
        require(interval.status == "APPROVED" || interval.status == "PENDING") { invalidSchedule }
        OccupiedRange(range(interval.startTime, interval.endTime), pending = interval.status == "PENDING")
    }
    val free = freeIntervals.map { interval ->
        val window = range(interval.startTime, interval.endTime)
        require(window.startMs >= epochMsAt(epochDay, open) && window.endMs <= epochMsAt(epochDay, close) &&
            occupied.none { it.range.overlaps(window.startMs, window.endMs) }) { invalidSchedule }
        window
    }
    val blockedReason = when {
        operationalStatus != "ACTIVE" -> unavailableLabel(unavailableReason, unavailableNote)
        !canBook -> "Only teachers can book this facility."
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
