package com.example.smart_campus.data.repository

import com.example.smart_campus.model.Role
import com.example.smart_campus.model.dto.*
import com.example.smart_campus.model.network.ApiService
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response

internal data class AdminData(val bookings: List<Booking>, val facilities: List<Facility>)

internal class AdminRepository(private val api: ApiService) {
    private val rooms = FacilityRepository(api)

    suspend fun load(): AdminData = coroutineScope {
        val facilities = async { rooms.getAllFacilities().getOrThrow() }
        val bookings = allPages("Invalid booking page.") { page ->
            api.getAllBookings(page = page, limit = PAGE_SIZE).adminData()
        }
        AdminData(bookings.distinctBy { it.bookingId }, facilities.await().distinctBy { it.facilityId })
    }

    // Fetch profiles only while the admin directory is open.
    suspend fun accounts(search: String, role: Role?, page: Int): PageResponse<User> {
        require(role != Role.UNKNOWN && page > 0)
        val data = api.getAdminUsers(search.trim().ifEmpty { null }, role?.name, page, 20).adminData()
        check(data.page == page && data.limit == 20 && data.total >= 0 &&
            data.items.size <= data.limit && data.items.distinctBy { it.userId }.size == data.items.size &&
            data.items.all {
                !it.userId.isNullOrBlank() && !it.fullName.isNullOrBlank() && !it.email.isNullOrBlank() &&
                    Role.from(it.role) != Role.UNKNOWN && (role == null || role.name == it.role)
            }) { "Invalid account page." }
        return data
    }

    suspend fun review(id: String, rejection: String?): Booking {
        val reason = rejection?.trim()
        require(reason == null || reason.length in 1..500) { "Enter a rejection reason of 1 to 500 characters." }
        val status = if (reason == null) "APPROVED" else "REJECTED"
        val result = api.reviewBookingStatus(id, ReviewBookingRequest(status, reason)).adminData()
        check(result.bookingId == id && result.status == status) { "Could not verify the review. Refresh bookings." }
        return result
    }

    suspend fun save(original: Facility?, form: CreateFacilityRequest, removePhoto: Boolean = false): FacilityMutationResponse {
        if (original == null) return FacilityMutationResponse(api.createFacility(form).adminData(), emptyList())

        // PATCH only edited fields. Explicit null clears notes/description and reopens a room.
        // Do not enable serializeNulls globally: approvals must omit rejectionReason.
        val before = patchGson.toJsonTree(original).asJsonObject
        val changes = JsonObject()
        for ((key, value) in patchGson.toJsonTree(form).asJsonObject.entrySet()) {
            // A missing photo must never erase one uploaded by another admin.
            if (key == "photoBase64" && value.isJsonNull && !removePhoto) continue
            if (before[key] != value) changes.add(key, value)
        }
        if (original.operationalStatus != form.operationalStatus && form.operationalStatus == "ACTIVE") {
            changes.add("unavailableReason", null)
            changes.add("unavailableNote", null)
        }
        if (changes.size() == 0) return FacilityMutationResponse(original, emptyList())
        val body = changes.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        return api.updateFacility(original.facilityId, body).adminData()
    }

    suspend fun deactivate(id: String) = api.deactivateFacility(id).adminData()

    private fun <T> Response<ApiResponse<T>>.adminData(): T = checked("Invalid server response (HTTP ${code()})")

    private companion object {
        val patchGson = GsonBuilder().serializeNulls().create()
    }
}
