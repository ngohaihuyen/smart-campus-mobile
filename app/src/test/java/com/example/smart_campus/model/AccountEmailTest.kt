package com.example.smart_campus.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountEmailTest {
    @Test fun acceptsSchoolAndDemoAccounts() {
        assertEquals("ng.an+lab@st.usth.edu.vn", normalizeAccountEmail("  Ng.An+Lab@ST.USTH.edu.vn "))
        assertEquals("student1@example.test", normalizeAccountEmail("student1@example.test"))
    }

    @Test fun rejectsMalformedAddresses() {
        for (raw in listOf(null, "", "user", "@usth.edu.vn", "a@@usth.edu.vn", "a b@example.test",
            "a@localhost", "a@-usth.edu.vn", "a@usth-.edu.vn", "a@usth..edu.vn", "a@usth.edu.vn.",
            ".a@example.test", "a.@example.test", "a..b@example.test", "a@usth.edu.12",
            "a@" + "x".repeat(64) + ".com", "a".repeat(65) + "@example.test")) {
            assertNull(raw, normalizeAccountEmail(raw))
        }
    }

    @Test fun matchesDatabaseLengthLimit() {
        val valid = "a".repeat(64) + "@" + ("b".repeat(62) + ".").repeat(2) + "c".repeat(60) + ".vn"
        assertEquals(254, valid.length)
        assertEquals(valid, normalizeAccountEmail(valid))
        assertNull(normalizeAccountEmail(valid + "n"))
    }
}
