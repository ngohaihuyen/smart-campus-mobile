package com.example.smart_campus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.smart_campus.data.dev.DevAutoLogin
import com.example.smart_campus.data.repository.FacilityRepository
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.ui.theme.screen_user.UserFacilityUiModel
import com.example.smart_campus.ui.theme.screen_user.toUiModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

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
    private val beforeLoad: suspend () -> Unit = {},
) : ViewModel() {

    private val _uiState = MutableStateFlow<FacilitiesUiState>(FacilitiesUiState.Loading)
    val uiState: StateFlow<FacilitiesUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.value = FacilitiesUiState.Loading
            try {
                beforeLoad()
            } catch (e: IOException) {
                _uiState.value = FacilitiesUiState.Error(FacilityRepository.CONNECTION_ERROR)
                return@launch
            }
            _uiState.value = repository.getAllFacilities().fold(
                onSuccess = { list -> FacilitiesUiState.Success(list.map { it.toUiModel() }) },
                onFailure = { e -> FacilitiesUiState.Error(e.message ?: "Không tải được danh sách phòng") },
            )
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                FacilitiesViewModel(
                    repository = FacilityRepository(RetrofitClient.apiService),
                    // TẠM THỜI: xóa khi task "Tích hợp đăng nhập" lưu token sau khi login
                    beforeLoad = { DevAutoLogin.ensureToken() },
                )
            }
        }
    }
}
