package com.example.smart_campus.model.dto

data class PageResponse<T>(
    val items: List<T>,
    val page: Int,
    val limit: Int,
    val total: Int
)

// A partial or missing page must not appear as a complete list or a zero count.
internal fun PageResponse<*>.isExpectedPage(requested: Int, received: Int): Boolean {
    // Gson can supply null for a missing field even when the Kotlin type is non-null.
    val rows: List<*>? = items
    return page == requested && limit > 0 && total >= received &&
        rows?.size == minOf(total - received, limit)
}
