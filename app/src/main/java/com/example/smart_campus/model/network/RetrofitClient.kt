package com.example.smart_campus.model.network

import android.content.Context
import com.example.smart_campus.BuildConfig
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
    // Nếu test trên điện thoại thật qua Wi-Fi, đổi thành IP LAN của máy Backend (VD: "http://192.168.1.242:3000/api/")
    private const val DEFAULT_BASE_URL = "http://10.0.2.2:3000/api/"

    private var baseUrl: String = DEFAULT_BASE_URL
    private lateinit var tokenStore: TokenStore
    private var onSessionExpired: (() -> Unit)? = null

    val gson: Gson = Gson()

    fun init(
        context: Context,
        customBaseUrl: String? = null,
        onUnauthorized: (() -> Unit)? = null
    ) {
        tokenStore = TokenStore(context.applicationContext)
        onSessionExpired = onUnauthorized
        if (!customBaseUrl.isNullOrBlank()) {
            baseUrl = if (customBaseUrl.endsWith("/")) customBaseUrl else "$customBaseUrl/"
        }
    }

    fun getTokenStore(): TokenStore {
        check(::tokenStore.isInitialized) {
            "Chưa gọi RetrofitClient.init(context) trước khi sử dụng."
        }
        return tokenStore
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BODY
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(
                AuthInterceptor(getTokenStore()) {
                    onSessionExpired?.invoke()
                }
            )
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
    fun parseError(response: Response<*>): ApiResponse<Nothing>? {
        val raw = response.errorBody()?.string() ?: return null
        return try {
            gson.fromJson(raw, ApiResponse::class.java) as? ApiResponse<Nothing>
        } catch (_: Exception) {
            null
        }
    }
}