package com.example.smart_campus.data.repository

import com.example.smart_campus.model.dto.Facility
import com.example.smart_campus.model.network.ApiService

/**
 * Lấy danh sách phòng từ backend: F01 danh sách, F02 chi tiết theo ID (docs/REST_API.md).
 * Backend trả tối đa 100 phòng mỗi trang, nên hàm này đi hết các trang rồi gộp lại.
 * Tìm kiếm / lọc sức chứa / trạng thái hoạt động được làm trên app (API giữ nguyên như hợp đồng).
 */
class FacilityRepository(private val api: ApiService) {

    suspend fun getAllFacilities(): Result<List<Facility>> = apiResult {
        allPages("Invalid facility response") { page ->
            api.getFacilities(sort = "name", page = page, limit = PAGE_SIZE).checked()
        }
    }

    suspend fun getFacility(id: String): Result<Facility> = apiResult("Invalid facility details") {
        val response = api.getFacilityDetail(id)
        val room = response.checked()
        if (room.facilityId != id) throw ApiException(response.code(), null, "Invalid facility response")
        room
    }
}
