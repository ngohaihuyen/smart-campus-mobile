package com.example.smart_campus.ui

import com.example.smart_campus.data.repository.ApiException
import com.example.smart_campus.data.repository.FacilityRepository
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestErrorsTest {
    @Test fun networkAndMalformedDataAreDifferent() {
        val offline = ApiException(null, null, FacilityRepository.CONNECTION_ERROR, IOException("timeout"))
        assertTrue(offline.userMessage(Request.SCHEDULE).contains("connection"))
        assertEquals(Request.SCHEDULE.fallback, ApiException(null, null, "Malformed JSON").userMessage(Request.SCHEDULE))
    }

    @Test fun lostWriteResponseDoesNotSuggestBlindResubmission() {
        for (request in listOf(Request.BOOK, Request.CANCEL, Request.SAVE)) {
            assertEquals(request.fallback, IOException("timeout").userMessage(request))
        }
        assertTrue(Request.BOOK.fallback.contains("My Bookings"))
    }

    @Test fun conflictAndAuthenticationErrorsGiveRelevantActions() {
        assertTrue(ApiException(409, "BOOKING_CONFLICT", "").userMessage(Request.BOOK).contains("another time"))
        assertTrue(ApiException(401, "INVALID_CREDENTIALS", "").userMessage(Request.LOGIN).contains("email or password"))
        assertTrue(ApiException(409, "BOOKING_ALREADY_PROCESSED", "").userMessage(Request.SAVE).contains("already"))
    }

    @Test fun diagnosticsNeverReachTheScreen() {
        for (request in Request.entries) {
            for (failure in listOf(IllegalStateException("secret"), ApiException(500, "INTERNAL_ERROR", "secret"))) {
                assertFalse(failure.userMessage(request).contains("secret"))
            }
        }
    }
}
