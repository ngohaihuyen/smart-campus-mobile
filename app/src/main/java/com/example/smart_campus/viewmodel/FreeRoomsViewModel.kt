package com.example.smart_campus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.theme.screen_user.dateParam
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Campus date with an optional one-hour filter. Keep the same selection when opening details. */
data class RoomSearch(val epochDay: Long, val startMinute: Int?) {
    val selection: TimeSelection? get() = startMinute?.let { TimeSelection(it, it + 60) }

    internal fun matches(day: DayAvailability): Boolean {
        return day.epochDay == epochDay && day.resolveSelection(selection) != null
    }
}

sealed interface FreeRoomsState {
    data object Checking : FreeRoomsState
    data class Ready(val freeFacilityIds: Set<String>, val failedCount: Int = 0) : FreeRoomsState
    data class Error(val message: String) : FreeRoomsState
}

class FreeRoomsViewModel(private val repository: BookingRepository) : ViewModel() {
    private val limit = Semaphore(4)

    // The caller's lifecycle and filter keys cancel the whole search, including all B01 requests.
    suspend fun check(facilityIds: List<String>, search: RoomSearch): FreeRoomsState = coroutineScope {
        val date = dateParam(search.epochDay)
        val results = facilityIds.distinct().map { id ->
            async {
                val result = limit.withPermit { repository.getAvailability(id, date) }
                id to result.mapCatching { data ->
                    search.matches(data.checkedDay(id, search.epochDay))
                }
            }
        }.awaitAll()
        val failed = results.count { it.second.isFailure }
        if (failed > 0 && failed == results.size) {
            FreeRoomsState.Error("Could not check availability. Tap Apply Filters to retry.")
        } else {
            FreeRoomsState.Ready(results.filter { it.second.getOrNull() == true }.map { it.first }.toSet(), failed)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { FreeRoomsViewModel(BookingRepository(RetrofitClient.apiService)) }
        }
    }
}
