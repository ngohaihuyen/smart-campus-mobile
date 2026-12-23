package com.example.smart_campus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.smart_campus.data.repository.FacilityRepository
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.Request
import com.example.smart_campus.ui.theme.screen_user.UserFacilityUiModel
import com.example.smart_campus.ui.theme.screen_user.toUiModel
import com.example.smart_campus.ui.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Trạng thái màn danh sách phòng. */
sealed interface FacilitiesUiState {
    data object Loading : FacilitiesUiState
    data class Success(val facilities: List<UserFacilityUiModel>) : FacilitiesUiState
    data class Error(val message: String) : FacilitiesUiState
}

/**
 * View -> ViewModel -> Repository -> Retrofit -> GET /api/facilities.
 * Tự tải khi mở màn hình; [load] dùng cho nút "Try again".
 */
class FacilitiesViewModel(
    private val repository: FacilityRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<FacilitiesUiState>(FacilitiesUiState.Loading)
    val uiState: StateFlow<FacilitiesUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun load() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            if (_uiState.value !is FacilitiesUiState.Success) _uiState.value = FacilitiesUiState.Loading
            _uiState.value = repository.getAllFacilities().fold(
                onSuccess = { list -> FacilitiesUiState.Success(list.map { it.toUiModel() }) },
                onFailure = { e -> FacilitiesUiState.Error(e.userMessage(Request.FACILITIES)) },
            )
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                FacilitiesViewModel(
                    repository = FacilityRepository(RetrofitClient.apiService),
                )
            }
        }
    }
}
