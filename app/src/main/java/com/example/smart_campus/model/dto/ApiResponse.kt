package com.example.smart_campus.model.dto

data class ApiResponse<T>(
    val success: Boolean,
    val message: String,
    val data: T?,
    val error: ApiError?
)

data class Health(
    val serverTime: String? = null,
    val allowedEmailDomains: List<String>? = null
)
