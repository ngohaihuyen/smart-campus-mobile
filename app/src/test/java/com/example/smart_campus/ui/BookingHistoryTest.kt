package com.example.smart_campus.ui

import com.example.smart_campus.model.dto.Booking
import com.example.smart_campus.ui.theme.screen_user.daysFromCivil
import org.junit.Assert.*
import org.junit.Test

class BookingHistoryTest {
    private val request = Booking(
        bookingId = "8", userId = "1", facilityId = "1",
        facilityName = "Phòng tự học A101", userFullName = "Nguyễn An",
        reason = "Study group", startTime = "2026-12-24T00:00:00Z", endTime = "2026-12-24T01:00:00Z",
        status = "PENDING", createdAt = "2026-12-21T15:04:00Z", updatedAt = "2026-12-21T15:04:00Z"
    )
    private val approved = request.copy(status = "APPROVED", reviewedAt = "2026-12-21T15:27:00Z")

    @Test fun filtersCombineUsingTheBookingDayInCampusTime() {
        val day = daysFromCivil(2026, 12, 24)
        val rows = BookingHistory(listOf(request, approved.copy(bookingId = "9")))
        assertEquals(listOf(request), rows.page(false, "PENDING", day, " a101 ").entries)
        assertEquals(listOf(approved.copy(bookingId = "9")), rows.page(false, query = "#9").entries)
        assertEquals(2, rows.page(false, query = "GROUP").total)
        assertEquals(0, rows.page(false, query = "Nguyễn").total)
        assertEquals(2, rows.page(true, query = "nguyễn").total)
        assertEquals(0, rows.page(false, day = day - 1).total)
        assertEquals(BookingSchedule("24 Dec 2026", "07:00 – 08:00"), request.schedule())
        val midnight = request.copy(startTime = "2026-12-23T17:01:00.000Z")
        assertEquals(1, BookingHistory(listOf(midnight)).page(true, day = day).total)
    }

    @Test fun currentDetailsSurviveMovingOutOfPending() {
        val before = BookingHistory(listOf(request)).page(true, "PENDING", selectedId = "8")
        assertEquals("PENDING", before.selected?.status)
        for (admin in listOf(true, false)) {
            val after = BookingHistory(listOf(approved)).page(admin, "PENDING", selectedId = "8")
            assertEquals(0, after.total)
            assertEquals(approved, after.selected)
            assertNull(BookingHistory(listOf(approved)).page(admin, selectedId = "99").selected)
        }
    }

    @Test fun previouslyApprovedCancellationRetainsBothEvents() {
        val cancelled = approved.copy(status = "CANCELLED", cancelledAt = "2026-12-21T17:01:00Z")
        assertEquals(listOf(
            "Submitted" to "21 Dec 2026 · 22:04",
            "Approved" to "21 Dec 2026 · 22:27",
            "Cancelled" to "22 Dec 2026 · 00:01"
        ), cancelled.historyEvents())
        assertEquals(listOf("Submitted", "Cancelled"), cancelled.copy(reviewedAt = null).historyEvents().map { it.first })
        assertEquals(listOf("Submitted"), request.historyEvents().map { it.first })
    }

    @Test fun rejectionPreservesReasonWithoutAnApprovalEvent() {
        val denied = approved.copy(status = "REJECTED", rejectionReason = "Room reserved for exams")
        val result = BookingHistory(listOf(denied)).page(false, "REJECTED", selectedId = "8")
        assertEquals("Room reserved for exams", result.selected?.rejectionReason)
        assertEquals(listOf("Submitted", "Rejected"), denied.historyEvents().map { it.first })
    }

    @Test fun newestFirstUsesNumericIdTiebreakerAndClampsAfterRemoval() {
        val rows = (1..21).map { request.copy(bookingId = it.toString()) }
        val history = BookingHistory(rows)
        val first = history.page(true)
        assertEquals(20, first.entries.size)
        assertEquals("21", first.entries.first().bookingId)
        assertEquals("2", first.entries.last().bookingId)
        assertEquals("1", history.page(false, page = 2).entries.single().bookingId)
        assertEquals(1, BookingHistory(rows.dropLast(1)).page(true, page = 2).page)
        val newest = request.copy(bookingId = "7", createdAt = "2026-12-21T16:00:00Z")
        val bigId = request.copy(bookingId = "18446744073709551615")
        assertEquals(listOf(newest, bigId, request), BookingHistory(listOf(request, bigId, newest)).page(true).entries)
    }

    @Test fun invalidTimestampsDoNotShowRawServerValuesOrInventEvents() {
        val invalid = approved.copy(startTime = "bad date", createdAt = "", reviewedAt = "invalid")
        assertEquals(BookingSchedule("—", "—"), invalid.schedule())
        assertTrue(invalid.historyEvents().isEmpty())
        assertTrue(BookingHistory(listOf(invalid)).page(false, day = daysFromCivil(2026,12,24)).entries.isEmpty())
    }
}
