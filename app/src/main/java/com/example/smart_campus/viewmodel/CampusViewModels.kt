package com.example.smart_campus.viewmodel

import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.smart_campus.data.repository.AdminRepository
import com.example.smart_campus.data.repository.AuthRepository
import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.data.repository.FacilityPhotoLoader
import com.example.smart_campus.data.repository.FacilityRepository
import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.model.network.RetrofitClient

// Only stateless repositories are shared. ViewModels and callbacks belong to their owners.
internal object CampusViewModels {
    private val bookings by lazy { BookingRepository(RetrofitClient.apiService) }
    private val rooms by lazy { FacilityRepository(RetrofitClient.apiService) }

    fun photoLoader() = FacilityPhotoLoader(RetrofitClient.apiService)

    val login = viewModelFactory {
        initializer { LoginViewModel(RetrofitClient.server, AuthRepository(RetrofitClient.apiService, RetrofitClient.sessions)) }
    }

    val admin = viewModelFactory {
        initializer { AdminViewModel(AdminRepository(RetrofitClient.apiService)) }
    }

    val facilities = viewModelFactory {
        initializer { FacilitiesViewModel(rooms) }
    }

    val freeRooms = viewModelFactory {
        initializer { FreeRoomsViewModel(bookings) }
    }

    fun dashboard(userId: String) = viewModelFactory {
        initializer { DashboardViewModel(userId, bookings, rooms) }
    }

    fun myBookings(userId: String, onCancelled: (Booking) -> Unit) = viewModelFactory {
        initializer { MyBookingsViewModel(userId, bookings, rooms, onCancelled) }
    }

    fun facilityDetails(facilityId: String, onCreated: (Booking) -> Unit, search: RoomSearch?) = viewModelFactory {
        initializer { FacilityDetailsViewModel(facilityId, bookings, rooms, onCreated, search) }
    }
}
