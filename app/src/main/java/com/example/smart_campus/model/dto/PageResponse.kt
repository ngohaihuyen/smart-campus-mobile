package com.example.smart_campus.model.dto

data class PageResponse<T>(
    val items: List<T>,
    val page: Int,
    val limit: Int,
    val total: Int
)