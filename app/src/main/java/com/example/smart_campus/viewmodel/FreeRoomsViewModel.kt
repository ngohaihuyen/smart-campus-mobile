package com.example.smart_campus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.theme.screen_user.TimeRange
import com.example.smart_campus.ui.theme.screen_user.dateParam
import com.example.smart_campus.ui.theme.screen_user.epochMsAt
import com.example.smart_campus.ui.theme.screen_user.isRangeFree
import com.example.smart_campus.ui.theme.screen_user.parseApiTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Kết quả lọc "phòng còn trống" theo ngày + giờ ở tab Facilities. */
sealed interface FreeRoomsState {
    data object Off : FreeRoomsState                                   // chưa chọn ngày/giờ: không lọc
    data object Checking : FreeRoomsState
    data class Ready(val freeFacilityIds: Set<String>) : FreeRoomsState
    data class Error(val message: String) : FreeRoomsState
}

/**
 * Người dùng chọn ngày + giờ -> ẩn các phòng đã có người đặt (PENDING/APPROVED) trong khoảng đó.
 * API F01 chưa lọc theo giờ nên app gọi B01 availability cho từng phòng đang hoạt động
 * (song song, tối đa [MAX_PARALLEL] request một lúc) rồi giữ lại phòng còn trống trọn khoảng.
 */
class FreeRoomsViewModel(
    private val repository: BookingRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<FreeRoomsState>(FreeRoomsState.Off)
    val state: StateFlow<FreeRoomsState> = _state.asStateFlow()

    private var checkJob: Job? = null

    fun check(facilityIds: List<String>, epochDay: Long, startMinute: Int, endMinute: Int) {
        checkJob?.cancel()
        if (facilityIds.isEmpty()) {
            _state.value = FreeRoomsState.Ready(emptySet())
            return
        }
        val startMs = epochMsAt(epochDay, startMinute)
        val endMs = epochMsAt(epochDay, endMinute)
        val date = dateParam(epochDay)
        checkJob = viewModelScope.launch {
            _state.value = FreeRoomsState.Checking
            val limit = Semaphore(MAX_PARALLEL)
            val results = facilityIds.map { id ->
                async { id to limit.withPermit { repository.getAvailability(id, date) } }
            }.awaitAll()

            val failures = results.mapNotNull { (_, result) -> result.exceptionOrNull() }
            if (failures.size == results.size) {
                _state.value = FreeRoomsState.Error(failures.first().message ?: "Không kiểm tra được phòng trống")
                return@launch
            }
            // Phòng gọi lỗi -> không chắc còn trống -> ẩn đi
            val freeIds = results.mapNotNull { (id, result) ->
                val availability = result.getOrNull() ?: return@mapNotNull null
                val free = availability.freeIntervals.mapNotNull { f ->
                    val s = parseApiTime(f.startTime) ?: return@mapNotNull null
                    val e = parseApiTime(f.endTime) ?: return@mapNotNull null
                    TimeRange(s, e)
                }
                id.takeIf { isRangeFree(free, startMs, endMs) }
            }.toSet()
            _state.value = FreeRoomsState.Ready(freeIds)
        }
    }

    fun clear() {
        checkJob?.cancel()
        _state.value = FreeRoomsState.Off
    }

    companion object {
        private const val MAX_PARALLEL = 4

        val Factory = viewModelFactory {
            initializer { FreeRoomsViewModel(BookingRepository(RetrofitClient.apiService)) }
        }
    }
}
