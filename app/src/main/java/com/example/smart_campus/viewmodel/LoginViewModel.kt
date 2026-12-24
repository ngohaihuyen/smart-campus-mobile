package com.example.smart_campus.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import com.example.smart_campus.data.local.SessionState
import com.example.smart_campus.data.repository.AuthRepository
import com.example.smart_campus.model.network.CampusServer
import com.example.smart_campus.model.network.campusUrl
import com.example.smart_campus.ui.Request
import com.example.smart_campus.ui.userMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Trạng thái màn đăng nhập. */
sealed interface LoginUiState {
    data object Idle : LoginUiState
    data object Loading : LoginUiState
    data class Success(val fullName: String) : LoginUiState
    data class Error(val message: String) : LoginUiState
}

/**
 * View -> ViewModel -> Repository -> Retrofit -> POST /api/auth/login.
 * Backend quyết định domain được phép và vai trò của tài khoản.
 */
class LoginViewModel internal constructor(
    private val server: CampusServer,
    private val repository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LoginUiState>(LoginUiState.Idle)
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    val session = repository.session
    internal val serverUrl = server.url

    internal suspend fun changeServer(input: String): Boolean {
        val candidate = campusUrl(input) ?: return false
        val changed = server.connect(candidate) {
            session.value == SessionState.LoggedOut && _uiState.value !is LoginUiState.Loading
        }
        if (changed) onStateHandled()
        return changed
    }

    private var checking: Job? = null

    // The admin tabs share one store across rotations. Clear it even on a background 401.
    internal val signedInOwner: ViewModelStoreOwner = object : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    init {
        viewModelScope.launch {
            session.collect { state ->
                if (state !is SessionState.LoggedIn) signedInOwner.viewModelStore.clear()
            }
        }
        restore()
    }

    override fun onCleared() = signedInOwner.viewModelStore.clear()

    fun restore() {
        if (checking?.isActive == true) return
        checking = viewModelScope.launch { repository.restore() }
    }

    fun logout() {
        checking?.cancel()
        repository.logout()
    }

    // Recheck the wall clock when returning from background or waking from sleep.
    suspend fun watchExpiry() {
        while (true) {
            val remaining = repository.remainingMillis()
            if (remaining <= 0) return
            delay(remaining)
        }
    }

    suspend fun emailDomains() = repository.emailDomains()

    fun login(email: String, password: String) {
        if (_uiState.value is LoginUiState.Loading) return
        if (password.length < 6) {
            _uiState.value = LoginUiState.Error("Use at least 6 characters.")
            return
        }

        viewModelScope.launch {
            _uiState.value = LoginUiState.Loading
            _uiState.value = repository.login(email, password).fold(
                onSuccess = { user -> LoginUiState.Success(user.fullName) },
                onFailure = { e -> LoginUiState.Error(e.userMessage(Request.LOGIN)) },
            )
        }
    }

    /** Gọi sau khi UI đã xử lý Success/Error (toast, chuyển màn) để không xử lý lại. */
    fun onStateHandled() {
        if (_uiState.value is LoginUiState.Success || _uiState.value is LoginUiState.Error) {
            _uiState.value = LoginUiState.Idle
        }
    }
}
