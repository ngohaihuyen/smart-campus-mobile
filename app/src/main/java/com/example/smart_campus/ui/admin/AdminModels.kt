package com.example.smart_campus.ui.admin

enum class BookingStatus { PENDING, APPROVED, REJECTED, CANCELLED }
enum class AccessPolicy { ALL, TEACHER_ONLY }
enum class FacilityStatus { ACTIVE, UNAVAILABLE }

data class AdminBooking(
    val id: String,
    val requester: String,
    val userId: String,
    val facility: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val purpose: String,
    val status: BookingStatus = BookingStatus.PENDING,
    val rejectionReason: String? = null,
    val submitted: String = "",
    val reviewed: String? = null,
    val cancelled: String? = null,
    val roomUnavailable: Boolean = false
)

data class AdminFacility(
    val id: String,
    val name: String,
    val type: String,
    val location: String,
    val capacity: Int,
    val description: String,
    val accessPolicy: AccessPolicy = AccessPolicy.ALL,
    val operationalStatus: FacilityStatus = FacilityStatus.ACTIVE,
    val unavailableReason: String? = null,
    val unavailableNote: String? = null,
    val photoVersion: String? = null,
    val newPhotoBase64: String? = null,
    val removePhoto: Boolean = false,
)
