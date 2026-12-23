package com.example.smart_campus.model.network

import com.example.smart_campus.data.local.SessionManager
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(private val sessions: SessionManager) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath
        val public = path.endsWith("/auth/login") || path.endsWith("/health")
        val session = if (public) null else sessions.currentSession()
        val builder = request.newBuilder().header("Accept", if (path.endsWith("/photo")) "image/jpeg" else "application/json")
        if (session != null) builder.header("Authorization", "Bearer ${session.token}")

        val response = chain.proceed(builder.build())
        if (response.code == 401 && session != null) sessions.onUnauthorized(session)
        return response
    }
}
