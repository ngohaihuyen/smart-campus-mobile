package com.example.smart_campus.viewmodel

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.smart_campus.data.repository.AuthRepository
import com.example.smart_campus.model.dto.User
import com.example.smart_campus.model.network.RetrofitClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Trạng thái màn đăng nhập. */
sealed interface LoginUiState {
    data object Idle : LoginUiState
    data object Loading : LoginUiState
    data class Success(val user: User) : LoginUiState
    data class Error(val message: String) : LoginUiState
}

/**
 * View -> ViewModel -> Repository -> Retrofit -> POST /api/auth/login.
 * Kiểm tra cơ bản trên app; quy tắc đuôi email theo role do backend quyết định.
 */
class LoginViewModel(
    private val repository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LoginUiState>(LoginUiState.Idle)
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun login(rawEmail: String, password: String) {
        if (_uiState.value is LoginUiState.Loading) return // chống bấm nhiều lần

        val email = rawEmail.trim().lowercase()
        val inputError = when {
            email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> "Vui lòng nhập email hợp lệ"
            password.length < 6 -> "Mật khẩu tối thiểu 6 ký tự"
            else -> null
        }
        if (inputError != null) {
            _uiState.value = LoginUiState.Error(inputError)
            return
        }

        viewModelScope.launch {
            _uiState.value = LoginUiState.Loading
            _uiState.value = repository.login(email, password).fold(
                onSuccess = { user -> LoginUiState.Success(user) },
                onFailure = { e -> LoginUiState.Error(e.message ?: "Đăng nhập thất bại") },
            )
        }
    }

    /** Gọi sau khi UI đã xử lý Success/Error (toast, chuyển màn) để không xử lý lại. */
    fun onStateHandled() {
        if (_uiState.value is LoginUiState.Success || _uiState.value is LoginUiState.Error) {
            _uiState.value = LoginUiState.Idle
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                LoginViewModel(
                    repository = AuthRepository(RetrofitClient.apiService, RetrofitClient.getTokenStore()),
                )
            }
        }
    }
}
