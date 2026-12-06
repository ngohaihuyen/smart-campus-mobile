package com.example.smart_campus.model.dto

data class Notification(
    val type: String, // "BOOKING_APPROVED" hoặc "BOOKING_REJECTED"
    val message: String,
    val createdAt: String,
    val booking: NotificationBooking
)

data class NotificationBooking(
    val bookingId: String,
    val status: String,
    val facilityName: String?,
    val rejectionReason: String?
)