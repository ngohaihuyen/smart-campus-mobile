package com.example.smart_campus.data.repository

import com.example.smart_campus.data.local.SessionManager
import com.example.smart_campus.model.User
import com.example.smart_campus.model.dto.LoginRequest
import com.example.smart_campus.model.network.ApiService
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.model.normalizeAccountEmail
import com.google.gson.JsonParseException
import java.io.IOException

class AuthRepository(
    private val api: ApiService,
    private val sessions: SessionManager,
) {
    val session = sessions.state

    /** Verify a restored JWT before showing protected screens, including Admin. */
    suspend fun restore() {
        val saved = sessions.pendingCheck() ?: return
        try {
            val response = api.getMe()
            val body = response.body()
            when {
                response.code() == 401 -> sessions.onUnauthorized(saved)
                response.isSuccessful && body?.success == true -> sessions.verified(saved, body.data)
                else -> sessions.checkFailed(saved)
            }
        } catch (_: IOException) {
            sessions.checkFailed(saved)
        } catch (_: JsonParseException) {
            sessions.checkFailed(saved)
        }
    }

    fun remainingMillis() = sessions.remainingMillis()
    fun logout() = sessions.logout()

    // A missing hint (offline or older API) must never prevent a login attempt.
    suspend fun emailDomains(): List<String> = try {
        api.checkHealth().body()?.takeIf { it.success }?.data?.allowedEmailDomains.orEmpty()
    } catch (_: IOException) {
        emptyList()
    } catch (_: JsonParseException) {
        emptyList()
    }

    suspend fun login(email: String, password: String): Result<User> {
        return try {
            val address = normalizeAccountEmail(email)
                ?: return Result.failure(IllegalArgumentException("Vui lòng nhập email hợp lệ"))
            val response = api.login(LoginRequest(address, password))
            val auth = response.body()?.takeIf { it.success }?.data
            if (response.isSuccessful && auth != null) {
                if (normalizeAccountEmail(auth.user?.email) != address) {
                    return Result.failure(ApiException(null, null, "Email tài khoản không khớp"))
                }
                val user = sessions.saveLogin(auth)
                    ?: return Result.failure(ApiException(null, null, "Thông tin đăng nhập không hợp lệ"))
                Result.success(user)
            } else {
                // HTTP lỗi (401 sai mật khẩu, 403 sai đuôi email...): body nằm trong errorBody()
                val error = if (response.isSuccessful) response.body() else RetrofitClient.parseError(response)
                val message = error?.message?.takeIf { it.isNotBlank() }
                    ?: "Đăng nhập thất bại (HTTP ${response.code()})"
                Result.failure(ApiException(response.code(), error?.error?.code, message))
            }
        } catch (e: IOException) {
            Result.failure(ApiException(null, null, FacilityRepository.CONNECTION_ERROR, e))
        } catch (e: JsonParseException) {
            Result.failure(ApiException(null, null, "Dữ liệu server trả về không đúng định dạng"))
        }
    }
}
