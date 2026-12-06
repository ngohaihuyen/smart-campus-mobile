package com.example.smart_campus.model.dto

import com.google.gson.JsonNull
import com.google.gson.JsonObject

data class Facility(
    val facilityId: String,
    val name: String,
    val type: String,
    val location: String,
    val capacity: Int,
    val description: String? = null,
    val accessPolicy: String,      // "ALL" hoặc "TEACHER_ONLY"
    val operationalStatus: String, // "ACTIVE" hoặc "UNAVAILABLE"
    val unavailableReason: String? = null, // "CLEANING", "MAINTENANCE", "OTHER"
    val unavailableNote: String? = null,
    val createdAt: String,
    val updatedAt: String
)

data class CreateFacilityRequest(
    val name: String,
    val type: String,
    val location: String,
    val capacity: Int,
    val description: String? = null,
    val accessPolicy: String, // "ALL" or "TEACHER_ONLY"
    val operationalStatus: String = "ACTIVE",
    val unavailableReason: String? = null,
    val unavailableNote: String? = null
)

data class UpdateFacilityRequest(
    val name: String? = null,
    val type: String? = null,
    val location: String? = null,
    val capacity: Int? = null,
    val description: String? = null,
    val accessPolicy: String? = null,
    val operationalStatus: String? = null, // "ACTIVE" or "UNAVAILABLE"
    val unavailableReason: String? = null, // "CLEANING", "MAINTENANCE", "OTHER"
    val unavailableNote: String? = null
) {
    companion object {
        // Bắt buộc gửi explicit null cho unavailableReason và unavailableNote khi mở lại phòng
        fun buildReopenBody(): JsonObject = JsonObject().apply {
            addProperty("operationalStatus", "ACTIVE")
            add("unavailableReason", JsonNull.INSTANCE)
            add("unavailableNote", JsonNull.INSTANCE)
        }
    }
}

data class FacilityMutationResponse(
    val facility: Facility,
    val affectedBookings: List<Booking>
)