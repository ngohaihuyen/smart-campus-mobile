package com.example.smart_campus.data.repository

import com.example.smart_campus.model.dto.ApiResponse
import com.example.smart_campus.model.dto.Facility
import com.example.smart_campus.model.dto.isExpectedPage
import com.example.smart_campus.model.network.ApiService
import com.example.smart_campus.model.network.RetrofitClient
import com.google.gson.JsonParseException
import java.io.IOException
import retrofit2.Response

/** Lỗi khi gọi API. [httpCode] = null khi không tới được server; [code] = error.code của backend (vd "UNAUTHORIZED"). */
class ApiException(
    val httpCode: Int?,
    val code: String?,
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

/**
 * Lấy danh sách phòng từ backend: F01 danh sách, F02 chi tiết theo ID (docs/REST_API.md).
 * Backend trả tối đa 100 phòng mỗi trang, nên hàm này đi hết các trang rồi gộp lại.
 * Tìm kiếm / lọc sức chứa / trạng thái hoạt động được làm trên app (API giữ nguyên như hợp đồng).
 */
class FacilityRepository(private val api: ApiService) {

    suspend fun getAllFacilities(): Result<List<Facility>> {
        val all = mutableListOf<Facility>()
        var page = 1
        try {
            while (true) {
                val response = api.getFacilities(sort = "name", page = page, limit = PAGE_SIZE)
                val data = response.body()?.takeIf { it.success }?.data
                if (!response.isSuccessful || data == null || !data.isExpectedPage(page, all.size)) {
                    return Result.failure(toApiException(response))
                }
                all += data.items
                if (all.size == data.total) break
                page++
            }
        } catch (e: IOException) {
            return Result.failure(ApiException(null, null, CONNECTION_ERROR, e))
        } catch (e: JsonParseException) {
            return Result.failure(ApiException(null, null, "Dữ liệu server trả về không đúng định dạng"))
        }
        return Result.success(all)
    }

    suspend fun getFacility(id: String): Result<Facility> = try {
        val response = api.getFacilityDetail(id)
        val body = response.body()
        val room = body?.data
        if (response.isSuccessful && body?.success == true && room?.facilityId == id) {
            Result.success(room)
        } else {
            Result.failure(toApiException(response))
        }
    } catch (e: IOException) {
        Result.failure(ApiException(null, null, CONNECTION_ERROR, e))
    } catch (e: JsonParseException) {
        Result.failure(ApiException(null, null, "Invalid facility details"))
    }

    private fun <T> toApiException(response: Response<ApiResponse<T>>): ApiException {
        // HTTP lỗi: body nằm trong errorBody(), dạng { success:false, message, error:{code} }
        val error = if (response.isSuccessful) response.body()?.takeUnless { it.success }
            else RetrofitClient.parseError(response)
        if (response.isSuccessful && error == null) return ApiException(response.code(), null, "Invalid facility response")
        val message = error?.message?.takeIf { it.isNotBlank() } ?: "Lỗi máy chủ (HTTP ${response.code()})"
        return ApiException(response.code(), error?.error?.code, message)
    }

    companion object {
        const val PAGE_SIZE = 100 // giới hạn tối đa của backend
        const val CONNECTION_ERROR =
            "Không kết nối được tới server. Kiểm tra backend đã chạy (npm run dev) và Base URL trong RetrofitClient."
    }
}
