package com.example.smart_campus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smart_campus.data.repository.AdminData
import com.example.smart_campus.data.repository.AdminRepository
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.dto.Facility
import com.example.smart_campus.model.dto.FacilityMutationResponse
import com.example.smart_campus.model.dto.PageResponse
import com.example.smart_campus.model.dto.User
import com.example.smart_campus.ui.Request
import com.example.smart_campus.ui.admin.AdminFacility
import com.example.smart_campus.ui.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal class AdminSnapshot(val data: AdminData) {
    val bookings = data.bookingRows()
    val facilities = data.facilities.map { it.adminRow() }
}

internal data class AdminUiState(
    val snapshot: AdminSnapshot? = null,
    val loadError: String? = null,
    val saving: Boolean = false,
    val notice: Pair<String, String>? = null,
    val completion: AdminCompletion? = null,
)

internal sealed interface AdminCompletion {
    data class Reviewed(val id: String, val approved: Boolean) : AdminCompletion
    data object Saved : AdminCompletion
    data object Closed : AdminCompletion
}

internal sealed interface AccountsUiState {
    data object Loading : AccountsUiState
    data object ResetPage : AccountsUiState
    data class Loaded(val accounts: PageResponse<User>) : AccountsUiState
    data class Error(val message: String) : AccountsUiState
}

internal class AdminViewModel(
    private val repository: AdminRepository,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ViewModel(scope) {
    private val _uiState = MutableStateFlow(AdminUiState())
    val uiState = _uiState.asStateFlow()
    private var loading: Job? = null

    // Cold flow: leaving Accounts or changing filters cancels the outstanding request.
    fun accounts(query: String, role: Role?, page: Int): Flow<AccountsUiState> = flow<AccountsUiState> {
        if (query.isNotBlank()) delay(300)
        val response = repository.accounts(query, role, page)
        emit(if (page > 1 && response.items.isEmpty()) AccountsUiState.ResetPage else AccountsUiState.Loaded(response))
    }.catch { error ->
        if (error is CancellationException || error !is Exception) throw error
        emit(AccountsUiState.Error(error.userMessage(Request.ACCOUNTS)))
    }

    fun dismissNotice() = _uiState.update { it.copy(notice = null) }

    fun consumeCompletion() = _uiState.update { it.copy(completion = null) }

    fun refresh() {
        if (_uiState.value.saving || loading?.isActive == true) return
        loading = viewModelScope.launch {
            try {
                val next = AdminSnapshot(repository.load())
                ensureActive()
                _uiState.update { it.copy(snapshot = next, loadError = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                _uiState.update { it.copy(loadError = e.userMessage(Request.ADMIN)) }
            }
        }
    }

    fun review(id: String, rejection: String?) = submit(AdminCompletion.Reviewed(id, rejection == null)) { old ->
        val reviewed = repository.review(id, rejection)
        Change(old.copy(bookings = old.bookings.map { if (it.bookingId == id) reviewed else it }))
    }

    fun save(original: Facility?, candidate: AdminFacility) = submit(AdminCompletion.Saved) { old ->
        updatedRooms(old, repository.save(original, candidate.request(), candidate.removePhoto))
    }

    fun deactivate(id: String) = submit(AdminCompletion.Closed) { old ->
        updatedRooms(old, repository.deactivate(id))
    }

    private data class Change(val data: AdminData, val notice: Pair<String, String>? = null)

    private fun updatedRooms(old: AdminData, result: FacilityMutationResponse): Change {
        val affected = result.affectedBookings
        val notice = if (affected.isNotEmpty()) {
            val ids = affected.take(10).joinToString { "#${it.bookingId} (${it.status})" }
            "Review affected bookings" to
                "${result.facility.name} is now unavailable. ${affected.size} bookings remain in place.\n\n$ids" +
                if (affected.size > 10) "\nSee Booking for all requests." else ""
        } else null
        val rooms = old.facilities.filterNot { it.facilityId == result.facility.facilityId } + result.facility
        return Change(old.copy(facilities = rooms.sortedBy { it.name }), notice)
    }

    private fun submit(completion: AdminCompletion, mutation: suspend (AdminData) -> Change) {
        val state = _uiState.value
        if (state.saving || state.completion != null) return
        val old = state.snapshot?.data ?: return
        _uiState.update { it.copy(saving = true) }
        loading?.cancel()
        viewModelScope.launch {
            try {
                val change = mutation(old)
                ensureActive()
                val next = AdminSnapshot(change.data)
                _uiState.update { it.copy(snapshot = next, notice = change.notice, completion = completion, saving = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                val notice = "Could not confirm changes" to e.userMessage(Request.SAVE)
                _uiState.update { it.copy(notice = notice, saving = false) }
            }
            // Reconcile with concurrent admin decisions, including after a conflict.
            refresh()
        }
    }
}
