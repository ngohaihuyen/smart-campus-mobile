package com.example.smart_campus.ui.admin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.smart_campus.data.repository.AdminData
import com.example.smart_campus.data.repository.AdminRepository
import com.example.smart_campus.model.dto.Facility
import com.example.smart_campus.model.dto.FacilityMutationResponse
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal class AdminSnapshot(val data: AdminData) {
    val bookings = data.bookingRows()
    val facilities = data.facilities.map { it.adminRow() }
}

// The signed-in graph owns this scope. Signing out drops both the snapshot and pending jobs.
internal class AdminStore(private val repository: AdminRepository, private val scope: CoroutineScope) {
    var snapshot by mutableStateOf<AdminSnapshot?>(null)
        private set
    var loadError by mutableStateOf<String?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    var notice by mutableStateOf<Pair<String, String>?>(null)
    private var loading: Job? = null

    fun refresh() {
        if (saving || loading?.isActive == true) return
        loading = scope.launch {
            try {
                val next = AdminSnapshot(repository.load())
                ensureActive()
                snapshot = next
                loadError = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                loadError = e.displayMessage()
            }
        }
    }

    fun review(id: String, rejection: String?, done: () -> Unit) = submit(done) { old ->
        val reviewed = repository.review(id, rejection)
        old.copy(bookings = old.bookings.map { if (it.bookingId == id) reviewed else it })
    }

    fun save(original: Facility?, candidate: AdminFacility, done: () -> Unit) = submit(done) { old ->
        updatedRooms(old, repository.save(original, candidate.request()))
    }

    fun deactivate(id: String, done: () -> Unit) = submit(done) { old ->
        updatedRooms(old, repository.deactivate(id))
    }

    private fun updatedRooms(old: AdminData, result: FacilityMutationResponse): AdminData {
        val affected = result.affectedBookings
        if (affected.isNotEmpty()) {
            val ids = affected.take(10).joinToString { "#${it.bookingId} (${it.status})" }
            notice = "Review affected bookings" to
                "${result.facility.name} is now unavailable. ${affected.size} bookings remain in place.\n\n$ids" +
                if (affected.size > 10) "\nSee Booking for all requests." else ""
        }
        val rooms = old.facilities.filterNot { it.facilityId == result.facility.facilityId } + result.facility
        return old.copy(facilities = rooms.sortedBy { it.name })
    }

    private fun submit(done: () -> Unit, mutation: suspend (AdminData) -> AdminData) {
        if (saving) return
        val old = snapshot?.data ?: return
        saving = true
        loading?.cancel()
        scope.launch {
            try {
                val updated = mutation(old)
                ensureActive()
                snapshot = AdminSnapshot(updated)
                done()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = "Could not confirm changes" to e.displayMessage()
            } finally {
                saving = false
                refresh()
            }
        }
    }

    private fun Exception.displayMessage() = when (this) {
        is IOException -> "Cannot reach the server. Check your connection and refresh."
        else -> message ?: "Invalid server response. Please refresh."
    }
}
