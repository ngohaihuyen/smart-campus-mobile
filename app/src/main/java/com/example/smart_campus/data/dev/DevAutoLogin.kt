package com.example.smart_campus.data.dev

import com.example.smart_campus.BuildConfig
import com.example.smart_campus.model.dto.LoginRequest
import com.example.smart_campus.model.network.RetrofitClient
import java.io.IOException

/**
 * TẠM THỜI - chỉ để chạy thử task "Tích hợp hiển thị danh sách phòng".
 *
 * API danh sách phòng (F01) bắt buộc có JWT, nhưng màn Login hiện chưa gọi API
 * (thuộc task "Tích hợp chức năng đăng nhập"). Vì vậy ở bản DEBUG, nếu chưa có token
 * thì tự đăng nhập bằng tài khoản mẫu trong database/seed.sql.
 *
 * XÓA file này (và lời gọi trong FacilitiesViewModel) khi tích hợp đăng nhập xong.
 */
object DevAutoLogin {
    private const val DEMO_EMAIL = "student1@example.test"
    private const val DEMO_PASSWORD = "CampusDemo123!"

    /** @throws IOException khi không tới được server (ViewModel báo lỗi kết nối ngay, khỏi chờ thêm F01). */
    suspend fun ensureToken() {
        if (!BuildConfig.DEBUG) return
        val tokenStore = RetrofitClient.getTokenStore()
        if (tokenStore.getToken() != null) return
        val auth = RetrofitClient.apiService.login(LoginRequest(DEMO_EMAIL, DEMO_PASSWORD)).body()?.data
        if (auth != null) tokenStore.saveToken(auth.accessToken, auth.expiresIn)
    }
}
