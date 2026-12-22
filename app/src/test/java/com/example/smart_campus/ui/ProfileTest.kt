package com.example.smart_campus.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class ProfileTest {
    @Test
    fun memberSinceUsesCampusMidnight() {
        assertEquals("31 Dec 2026", formatMemberSince(Instant.parse("2026-12-31T16:59:59Z")))
        assertEquals("01 Jan 2027", formatMemberSince(Instant.parse("2026-12-31T17:00:00Z")))
    }
}
