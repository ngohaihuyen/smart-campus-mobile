package com.example.smart_campus.ui.theme.screen_user

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingTimeLogicTest {

    private val day = daysFromCivil(2030, 1, 15) // thứ Ba

    private fun at(hour: Int, minute: Int = 0) = epochMsAt(day, hour * 60 + minute)

    @Test
    fun civilDateConversionRoundTrips() {
        assertEquals(0L, daysFromCivil(1970, 1, 1))
        assertEquals(21929L, day)
        assertEquals(11016L, daysFromCivil(2000, 2, 29))
        assertEquals(-1L, daysFromCivil(1969, 12, 31))
        assertEquals(CivilDate(2024, 3, 1), civilFromDays(19783))
        for (d in listOf(-1L, 0L, 11016L, 19783L, 20805L, 21929L)) {
            val c = civilFromDays(d)
            assertEquals(d, daysFromCivil(c.year, c.month, c.day))
        }
    }

    @Test
    fun labelsUseCampusCalendar() {
        assertEquals("2030-01-15", dateParam(day))
        assertEquals("Tuesday, January 15, 2030", dateLongLabel(day))
        assertEquals("Jan 15, 2030", dateShortLabel(day))
        assertEquals("Friday, December 18, 2026", dateLongLabel(20805))
        assertEquals("Today", dateChipLabel(day, day))
        assertEquals("Tomorrow", dateChipLabel(day + 1, day))
        assertEquals("Thu 17/01", dateChipLabel(day + 2, day))
        assertEquals("09:30", clockLabel(570))
        assertEquals("1h30m", durationLabel(90))
        assertEquals("2h", durationLabel(120))
        assertEquals("30m", durationLabel(30))
    }

    @Test
    fun sendsRfc3339WithVietnamOffset() {
        assertEquals("2030-01-15T09:00:00+07:00", toRfc3339(day, 9 * 60))
        assertEquals("2030-01-16T00:00:00+07:00", toRfc3339(day, 24 * 60))
    }

    @Test
    fun parsesServerUtcTimes() {
        // 09:00 giờ VN = 02:00 UTC
        assertEquals(1_894_672_800_000L, parseApiTime("2030-01-15T02:00:00Z"))
        assertEquals(at(9), parseApiTime("2030-01-15T02:00:00Z"))
        assertEquals(at(9), parseApiTime("2030-01-15T09:00:00+07:00"))
        assertNull(parseApiTime("2030-01-15T09:00:00"))
        assertNull(parseApiTime(null))
        assertEquals(420, parseClockMinutes("07:00:00"))
        assertEquals(1260, parseClockMinutes("21:00"))
        assertNull(parseClockMinutes("7h"))
    }

    @Test
    fun campusDayStartsAt17hUtc() {
        // 2030-01-14T17:00:00Z = 00:00 ngày 15/01 ở Việt Nam
        val midnight = parseApiTime("2030-01-14T17:00:00Z")!!
        assertEquals(day, campusDay(midnight))
        assertEquals(day - 1, campusDay(midnight - 1))
        assertEquals(0, campusMinuteOfDay(midnight))
        assertEquals(9 * 60, campusMinuteOfDay(at(9)))
    }

    private val occupied = listOf(
        OccupiedRange(TimeRange(at(9), at(10)), pending = false),
        OccupiedRange(TimeRange(at(13), at(14, 30)), pending = true),
    )
    private val free = listOf(
        TimeRange(at(7), at(9)),
        TimeRange(at(10), at(13)),
        TimeRange(at(14, 30), at(21)),
    )

    @Test
    fun slotsShowBookedTimes() {
        val slots = slotStates(day, 7 * 60, 21 * 60, occupied, free)
        assertEquals(28, slots.size) // 07:00 -> 21:00, mỗi ô 30 phút
        fun slotAt(hour: Int, minute: Int = 0) = slots[(hour * 60 + minute - 7 * 60) / 30]
        assertEquals(SlotState.FREE, slotAt(8, 30))
        assertEquals(SlotState.APPROVED, slotAt(9))
        assertEquals(SlotState.APPROVED, slotAt(9, 30))
        assertEquals(SlotState.FREE, slotAt(10))
        assertEquals(SlotState.PENDING, slotAt(13))
        assertEquals(SlotState.PENDING, slotAt(14))
        assertEquals(SlotState.FREE, slotAt(14, 30))
        assertEquals(SlotState.FREE, slotAt(20, 30))
    }

    @Test
    fun pastOrClosedSlotsAreUnavailable() {
        // Server chỉ trả khung trống từ "bây giờ" (VD 10:07) -> ô 10:00 không đặt được nữa
        val slots = slotStates(day, 7 * 60, 21 * 60, emptyList(), listOf(TimeRange(at(10, 7), at(21))))
        assertEquals(SlotState.UNAVAILABLE, slots[0])
        assertEquals(SlotState.UNAVAILABLE, slots[6]) // 10:00
        assertEquals(SlotState.FREE, slots[7])        // 10:30
    }

    @Test
    fun cannotPickTimesOverlappingABooking() {
        assertTrue(isRangeFree(free, at(8), at(9)))     // chạm mép lịch 9:00 vẫn được
        assertFalse(isRangeFree(free, at(8), at(9, 30)))
        assertFalse(isStartSelectable(day, 9 * 60, free))
        assertTrue(isStartSelectable(day, 10 * 60, free))
        assertTrue(isEndSelectable(day, 11 * 60, 13 * 60, free))
        assertFalse(isEndSelectable(day, 12 * 60, 13 * 60 + 30, free))
    }

    @Test
    fun endOptionsRespectMaxDurationAndClosingTime() {
        assertEquals(listOf(570, 600, 630, 660), endOptions(540, 1260, 120))
        assertEquals(listOf(1230, 1260), endOptions(1200, 1260, 120))
        assertEquals(emptyList<Int>(), endOptions(1260, 1260, 120))
    }

    @Test
    fun defaultEndStopsBeforeNextBooking() {
        assertEquals(9 * 60, defaultEnd(day, 8 * 60 + 30, 21 * 60, 120, free)) // chỉ còn 30 phút trước 9:00
        assertEquals(11 * 60, defaultEnd(day, 10 * 60, 21 * 60, 120, free))   // mặc định 1 tiếng
        assertNull(defaultEnd(day, 9 * 60, 21 * 60, 120, free))               // 9:00 đã bị đặt
    }

    @Test
    fun upcomingDaysStartToday() {
        val days = upcomingDays(at(23, 30)) // 23:30 giờ VN vẫn là ngày 15
        assertEquals(BOOKING_DAYS_AHEAD, days.size)
        assertEquals(day, days.first())
        assertEquals(day + 6, days.last())
    }
}
