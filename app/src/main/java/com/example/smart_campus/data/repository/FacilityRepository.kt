package com.example.smart_campus.data.repository

import com.example.smart_campus.model.dto.ApiResponse
import com.example.smart_campus.model.dto.Facility
import com.example.smart_campus.model.dto.PageResponse
import com.example.smart_campus.model.network.ApiService
import com.example.smart_campus.model.network.RetrofitClient
import com.google.gson.JsonParseException
import retrofit2.Response
import java.io.IOException

/** Lỗi khi gọi API. [httpCode] = null khi không tới được server; [code] = error.code của backend (vd "UNAUTHORIZED"). */
class ApiException(val httpCode: Int?, val code: String?, message: String) : Exception(message)

/**
 * Lấy danh sách phòng từ backend: F01 GET /api/facilities (docs/REST_API.md).
 * Backend trả tối đa 100 phòng mỗi trang, nên hàm này đi hết các trang rồi gộp lại.
 * Tìm kiếm / lọc sức chứa / "Available Today" được làm trên app (API giữ nguyên như hợp đồng).
 */
class FacilityRepository(private val api: ApiService) {

    suspend fun getAllFacilities(): Result<List<Facility>> {
        val all = mutableListOf<Facility>()
        var page = 1
        try {
            while (true) {
                val response = api.getFacilities(sort = "name", page = page, limit = PAGE_SIZE)
                val data: PageResponse<Facility>? = response.body()?.data
                if (!response.isSuccessful || data == null) return Result.failure(toApiException(response))

                all += data.items
                if (data.items.isEmpty() || all.size >= data.total) break
                page++
            }
        } catch (e: IOException) {
            return Result.failure(ApiException(null, null, CONNECTION_ERROR))
        } catch (e: JsonParseException) {
            return Result.failure(ApiException(null, null, "Dữ liệu server trả về không đúng định dạng"))
        }
        return Result.success(all)
    }

    private fun toApiException(response: Response<ApiResponse<PageResponse<Facility>>>): ApiException {
        // HTTP lỗi: body nằm trong errorBody(), dạng { success:false, message, error:{code} }
        val error = if (response.isSuccessful) response.body() else RetrofitClient.parseError(response)
        val message = error?.message?.takeIf { it.isNotBlank() } ?: "Lỗi máy chủ (HTTP ${response.code()})"
        return ApiException(response.code(), error?.error?.code, message)
    }

    companion object {
        const val PAGE_SIZE = 100 // giới hạn tối đa của backend
        const val CONNECTION_ERROR =
            "Không kết nối được tới server. Kiểm tra backend đã chạy (npm run dev) và Base URL trong RetrofitClient."
    }
}
