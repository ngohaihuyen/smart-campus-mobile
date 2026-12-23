package com.example.smart_campus.viewmodel

import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.data.repository.FacilityRepository
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.dto.Facility
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

// Keep failures independent: My Bookings can use the room name embedded in a booking,
// and Home can show the number of active rooms even if fetching bookings failed.
internal data class UserBookingData(
    val bookings: Result<List<Booking>>,
    val facilities: List<Facility>?,
)

internal suspend fun loadUserBookingData(
    bookings: BookingRepository,
    facilities: FacilityRepository,
): UserBookingData = coroutineScope {
    val rooms = async { facilities.getAllFacilities() }
    UserBookingData(bookings.getMyBookings(), rooms.await().getOrNull())
}

internal fun List<Booking>.forUser(userId: String) =
    filter { it.userId == userId }.distinctBy { it.bookingId }
