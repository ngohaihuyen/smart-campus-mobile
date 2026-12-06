package com.example.smart_campus.model.dto

data class Booking(
    val bookingId: String,
    val userId: String,
    val facilityId: String,
    val userFullName: String? = null, // Trả về ở AD01, AD02
    val facilityName: String? = null, // Trả về ở B02, B03, B04, AD01, AD02
    val startTime: String,
    val endTime: String,
    val reason: String,
    val status: String, // "PENDING", "APPROVED", "REJECTED", "CANCELLED"
    val rejectionReason: String? = null,
    val reviewedBy: String? = null,
    val reviewedAt: String? = null,
    val cancelledAt: String? = null,
    val createdAt: String,
    val updatedAt: String
)

data class CreateBookingRequest(
    val facilityId: String,
    val startTime: String, // RFC 3339 có giây + múi giờ, VD: "2030-01-15T09:00:00+07:00"
    val endTime: String,   // RFC 3339 có giây + múi giờ, VD: "2030-01-15T11:00:00+07:00"
    val reason: String
)

data class ReviewBookingRequest(
    val status: String, // "APPROVED" or "REJECTED"
    val rejectionReason: String? = null // Chỉ gửi khi status = "REJECTED"
)