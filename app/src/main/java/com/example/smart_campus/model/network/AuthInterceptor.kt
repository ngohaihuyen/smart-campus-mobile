package com.example.smart_campus.model.network

import android.content.Context
import android.content.SharedPreferences
import okhttp3.Interceptor
import okhttp3.Response

class TokenStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("smart_campus_auth", Context.MODE_PRIVATE)

    fun saveToken(token: String, expiresInSeconds: Long) {
        val expiresAtMillis = System.currentTimeMillis() + expiresInSeconds * 1000L
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putLong(KEY_EXPIRES_AT, expiresAtMillis)
            .apply()
    }

    fun getToken(): String? {
        val token = prefs.getString(KEY_TOKEN, null) ?: return null
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        if (expiresAt > 0L && System.currentTimeMillis() >= expiresAt) {
            clear()
            return null
        }
        return token
    }

    fun clear() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_EXPIRES_AT)
            .apply()
    }

    companion object {
        private const val KEY_TOKEN = "access_token"
        private const val KEY_EXPIRES_AT = "expires_at"
    }
}

class AuthInterceptor(
    private val tokenStore: TokenStore,
    private val onUnauthorized: () -> Unit
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val path = originalRequest.url.encodedPath

        val isPublicRoute = path.endsWith("/auth/login") || path.endsWith("/health")

        val requestBuilder = originalRequest.newBuilder()
            .header("Accept", "application/json")

        val token = tokenStore.getToken()
        if (!isPublicRoute && !token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }

        val response = chain.proceed(requestBuilder.build())

        // 401 ở /auth/login là sai mật khẩu; 401 ở các route khác là thiếu/hết hạn JWT
        if (response.code == 401 && !path.endsWith("/auth/login")) {
            tokenStore.clear()
            onUnauthorized()
        }

        return response
    }
}
