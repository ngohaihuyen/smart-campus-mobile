package com.example.smart_campus.model.dto

data class Availability(
    val facilityId: String,
    val date: String,
    val timeZone: String,
    val operationalStatus: String,
    val unavailableReason: String?,
    val unavailableNote: String?,
    val canBook: Boolean,
    val openingTime: String,
    val closingTime: String,
    val maxDurationMinutes: Int,
    val occupiedIntervals: List<OccupiedInterval>,
    val freeIntervals: List<TimeInterval>
)

data class OccupiedInterval(
    val startTime: String,
    val endTime: String,
    val status: String // "APPROVED" (Đã đặt) hoặc "PENDING" (Đợi duyệt)
)

data class TimeInterval(
    val startTime: String,
    val endTime: String
)