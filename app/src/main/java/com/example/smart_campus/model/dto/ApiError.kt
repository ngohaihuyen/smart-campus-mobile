package com.example.smart_campus.model.dto

data class ApiError(
    val code: String,
    val conflicts: List<ConflictIntervalDto>? = null
)

data class ConflictIntervalDto(
    val startTime: String,
    val endTime: String,
    val status: String // "APPROVED" or "PENDING"
)