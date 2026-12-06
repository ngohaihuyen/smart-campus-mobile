package com.example.smart_campus.data.repository

import com.example.smart_campus.model.dto.LoginRequest
import com.example.smart_campus.model.dto.User
import com.example.smart_campus.model.network.ApiService
import com.example.smart_campus.model.network.RetrofitClient
import com.example.smart_campus.model.network.TokenStore
import com.google.gson.JsonParseException
import java.io.IOException

/**
 * Đăng nhập với backend: A02 POST /api/auth/login (docs/REST_API.md).
 * Thành công -> lưu JWT vào [TokenStore] để AuthInterceptor tự gắn "Bearer <token>" cho các API sau.
 */
class AuthRepository(
    private val api: ApiService,
    private val tokenStore: TokenStore,
) {

    suspend fun login(email: String, password: String): Result<User> {
        return try {
            val response = api.login(LoginRequest(email, password))
            val auth = response.body()?.data
            if (response.isSuccessful && auth != null) {
                tokenStore.saveToken(auth.accessToken, auth.expiresIn)
                Result.success(auth.user)
            } else {
                // HTTP lỗi (401 sai mật khẩu, 403 sai đuôi email...): body nằm trong errorBody()
                val error = if (response.isSuccessful) response.body() else RetrofitClient.parseError(response)
                val message = error?.message?.takeIf { it.isNotBlank() }
                    ?: "Đăng nhập thất bại (HTTP ${response.code()})"
                Result.failure(ApiException(response.code(), error?.error?.code, message))
            }
        } catch (e: IOException) {
            Result.failure(ApiException(null, null, FacilityRepository.CONNECTION_ERROR))
        } catch (e: JsonParseException) {
            Result.failure(ApiException(null, null, "Dữ liệu server trả về không đúng định dạng"))
        }
    }

    /** Đăng xuất: xóa token đã lưu. */
    fun logout() = tokenStore.clear()
}
