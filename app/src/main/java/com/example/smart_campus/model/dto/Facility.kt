package com.example.smart_campus.model.dto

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
    val updatedAt: String,
    val photoVersion: String? = null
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
    val unavailableNote: String? = null,
    val photoBase64: String? = null
)

data class FacilityMutationResponse(
    val facility: Facility,
    val affectedBookings: List<Booking>
)