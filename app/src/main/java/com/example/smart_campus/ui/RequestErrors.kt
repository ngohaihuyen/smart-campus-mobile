package com.example.smart_campus.ui

import com.example.smart_campus.data.repository.ApiException
import java.io.IOException

// Keep server diagnostics out of the UI. A lost response to a write does not prove it failed.
internal enum class Request(val fallback: String) {
    LOGIN("Could not sign in. Please try again."),
    FACILITIES("Could not load facilities."),
    DETAILS("Could not load this facility."),
    SCHEDULE("Could not load the schedule. Try again before booking."),
    BOOKINGS("Could not load your bookings."),
    BOOK("Could not confirm your request. Check My Bookings before trying again."),
    CANCEL("Could not confirm cancellation. Refresh My Bookings to check the status."),
    ADMIN("Could not refresh admin data."),
    SAVE("Could not confirm the changes. Refresh to check the latest status."),
    ACCOUNTS("Could not load accounts.")
}

internal fun Throwable.userMessage(request: Request): String {
    val api = this as? ApiException
    val write = request == Request.BOOK || request == Request.CANCEL || request == Request.SAVE
    if (this is IOException || api?.cause is IOException) {
        if (request == Request.LOGIN) return "Cannot reach the server. Check Wi-Fi and the server address below."
        return if (write) request.fallback else "Check your internet connection."
    }
    return when (api?.code) {
        "INVALID_PHOTO" -> "Could not save this photo. Choose another image and try again."
        "INVALID_CREDENTIALS" -> "Incorrect email or password. Please try again."
        "UNAUTHORIZED" -> "Your session expired. Please sign in again."
        "FORBIDDEN" -> if (request == Request.LOGIN) "Use an active campus account with an accepted email domain."
            else "Your account does not have permission for this action."
        "FACILITY_ACCESS_DENIED" -> "Only teachers can book this facility."
        "BOOKING_CONFLICT" -> "This time is no longer available. Choose another time."
        "INVALID_BOOKING_TIME" -> "Choose a future time within the facility’s opening hours and duration limit."
        "FACILITY_NOT_FOUND" -> "This facility is no longer available."
        "FACILITY_UNAVAILABLE" -> "This facility is closed for bookings."
        "BOOKING_NOT_FOUND" -> "This booking is no longer available."
        "NOT_BOOKING_OWNER" -> "You can only cancel your own bookings."
        "BOOKING_NOT_CANCELLABLE" -> "This booking can no longer be cancelled. Check its latest status."
        "BOOKING_ALREADY_PROCESSED" -> "This request has already been reviewed. Check the updated booking."
        "BOOKING_STARTED" -> "The start time has passed. This booking cannot be approved."
        "DATABASE_BUSY" -> "The service is busy. Please try again shortly."
        "VALIDATION_ERROR" -> "Check the required fields and try again."
        else -> request.fallback
    }
}
