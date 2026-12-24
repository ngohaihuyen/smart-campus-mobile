package com.example.smart_campus.model.network

import android.content.Context
import com.example.smart_campus.BuildConfig
import com.example.smart_campus.data.local.SessionManager
import com.example.smart_campus.data.local.TokenStorage
import com.example.smart_campus.model.dto.ApiResponse
import com.google.gson.Gson
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    internal lateinit var server: CampusServer
        private set

    lateinit var sessions: SessionManager
        private set

    val gson: Gson = Gson()

    @Synchronized
    fun init(context: Context) {
        // Activity recreation must keep the same instance used by OkHttp.
        if (::sessions.isInitialized) return
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("campus_server", Context.MODE_PRIVATE)
        server = CampusServer(
            saved = prefs.getString("address", null),
            persist = { prefs.edit().putString("address", it).apply() }
        )
        sessions = SessionManager(TokenStorage(app) { server.url.value.address })
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BASIC
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(false)
            .addInterceptor(AuthInterceptor(sessions))
            .addInterceptor(loggingInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(server.url.value)
            .callFactory { request -> okHttpClient.newCall(server.route(request)) }
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    val apiService: ApiService by lazy {
        retrofit.create(ApiService::class.java)
    }

    // Bóc tách thông báo lỗi và danh sách conflicts từ errorBody khi HTTP != 2xx
    fun parseError(response: Response<*>): ApiResponse<*>? {
        val raw = response.errorBody()?.string() ?: return null
        return try {
            gson.fromJson(raw, ApiResponse::class.java)
        } catch (_: Exception) {
            null
        }
    }
}
