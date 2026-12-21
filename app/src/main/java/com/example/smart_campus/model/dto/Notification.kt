package com.example.smart_campus.model.dto

// GET /notifications embeds the same scoped booking returned by GET /bookings/my.
data class Notification(
    val type: String,
    val message: String,
    val createdAt: String,
    val booking: Booking
)
