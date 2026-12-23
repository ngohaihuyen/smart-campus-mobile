package com.example.smart_campus.data.repository

import com.example.smart_campus.model.dto.ApiResponse
import com.example.smart_campus.model.dto.PageResponse
import com.example.smart_campus.model.dto.isExpectedPage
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

internal const val CONNECTION_ERROR =
    "Không kết nối được tới server. Kiểm tra backend đã chạy (npm run dev) và Base URL trong RetrofitClient."

// Catch only transport, decoding and API errors. Cancellation belongs to the caller.
internal suspend fun <T> apiResult(
    invalidJson: String = "Dữ liệu server trả về không đúng định dạng",
    request: suspend () -> T,
): Result<T> = try {
    Result.success(request())
} catch (e: ApiException) {
    Result.failure(e)
} catch (e: IOException) {
    Result.failure(ApiException(null, null, CONNECTION_ERROR, e))
} catch (e: JsonParseException) {
    Result.failure(ApiException(null, null, invalidJson))
}

internal fun <T> Response<ApiResponse<T>>.checked(
    fallback: String = "Lỗi máy chủ (HTTP ${code()})",
): T {
    val body = body()
    if (isSuccessful && body?.success == true) body.data?.let { return it }
    val envelope = if (isSuccessful) body else RetrofitClient.parseError(this)
    throw ApiException(code(), envelope?.error?.code, envelope?.message?.takeIf { it.isNotBlank() } ?: fallback)
}

// Bookings and facilities require the entire list. Accounts intentionally loads one page at a time.
internal const val PAGE_SIZE = 100

internal suspend fun <T> allPages(
    invalidPage: String,
    request: suspend (Int) -> PageResponse<T>,
): List<T> {
    val rows = mutableListOf<T>()
    var page = 1
    while (true) {
        val batch = request(page)
        if (!batch.isExpectedPage(page, rows.size)) throw ApiException(null, null, invalidPage)
        rows += batch.items
        if (rows.size == batch.total) return rows
        page++
    }
}
