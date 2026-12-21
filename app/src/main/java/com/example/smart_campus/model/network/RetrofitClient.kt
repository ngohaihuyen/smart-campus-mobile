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
    // Mặc định trỏ tới localhost của máy host khi chạy Android Emulator.
    // Khi chạy máy thật, dùng IP của máy chạy backend trên cùng Wi-Fi và chỉ giữ thay đổi ở local.
    private const val DEFAULT_BASE_URL = "http://10.0.2.2:3000/api/"

    private var baseUrl: String = DEFAULT_BASE_URL
    lateinit var sessions: SessionManager
        private set

    val gson: Gson = Gson()

    @Synchronized
    fun init(context: Context, customBaseUrl: String? = null) {
        // Activity recreation must keep the same instance used by OkHttp.
        if (::sessions.isInitialized) return
        sessions = SessionManager(TokenStorage(context.applicationContext))
        if (!customBaseUrl.isNullOrBlank()) {
            baseUrl = if (customBaseUrl.endsWith("/")) customBaseUrl else "$customBaseUrl/"
        }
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
            .addInterceptor(AuthInterceptor(sessions))
            .addInterceptor(loggingInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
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
