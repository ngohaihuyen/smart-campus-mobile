package com.example.smart_campus.ui.theme.screen_user

/*
 * Xử lý ngày giờ cho đặt phòng (thuần Kotlin, không phụ thuộc Android -> test bằng JUnit).
 *
 * Quy ước giống backend (backend/src/utils/time.js):
 * - Giờ campus = Asia/Ho_Chi_Minh, luôn UTC+7 (Việt Nam không có giờ mùa hè).
 * - Gửi lên server: RFC 3339 có giây + múi giờ, VD "2026-12-20T09:00:00+07:00".
 * - Server trả về UTC, VD "2026-12-20T02:00:00Z".
 *
 * Không dùng java.time vì minSdk = 24 (java.time cần API 26 hoặc desugaring).
 * Một "ngày" = số ngày kể từ 1970-01-01 theo giờ campus; một "giờ" = số phút trong ngày (0..1440).
 */

const val CAMPUS_OFFSET_MS = 7 * 60 * 60 * 1000L
const val DAY_MS = 24 * 60 * 60 * 1000L
private const val MINUTE_MS = 60_000L

/** Mỗi ô trên thanh thời gian / mỗi bước chọn giờ = 30 phút. */
const val SLOT_MINUTES = 30

/** Giờ mở/đóng cửa mặc định của backend (OPENING_TIME / CLOSING_TIME), dùng khi chưa có dữ liệu từ API. */
const val DEFAULT_OPENING_MINUTES = 7 * 60
const val DEFAULT_CLOSING_MINUTES = 21 * 60

/** Số ngày cho phép chọn, tính từ hôm nay. */
const val BOOKING_DAYS_AHEAD = 7

/** Một khoảng thời gian [startMs, endMs) tính bằng epoch millis. */
data class TimeRange(val startMs: Long, val endMs: Long) {
    fun overlaps(startMs: Long, endMs: Long): Boolean = this.startMs < endMs && this.endMs > startMs
}

/** Khoảng đã có người giữ chỗ: PENDING (chờ duyệt) hoặc APPROVED (đã duyệt). */
data class OccupiedRange(val range: TimeRange, val pending: Boolean)

/** Trạng thái một ô 30 phút trên thanh thời gian. */
enum class SlotState { FREE, APPROVED, PENDING, UNAVAILABLE }

// ---------------- Ngày & giờ campus ----------------

fun campusDay(epochMs: Long): Long = (epochMs + CAMPUS_OFFSET_MS).floorDiv(DAY_MS)

fun campusMinuteOfDay(epochMs: Long): Int = ((epochMs + CAMPUS_OFFSET_MS).mod(DAY_MS) / MINUTE_MS).toInt()

/** Thời điểm [minuteOfDay] của ngày campus [day] -> epoch millis. */
fun epochMsAt(day: Long, minuteOfDay: Int): Long = day * DAY_MS + minuteOfDay * MINUTE_MS - CAMPUS_OFFSET_MS

/** Các ngày cho chọn: hôm nay và [count - 1] ngày sau. */
fun upcomingDays(nowMs: Long, count: Int = BOOKING_DAYS_AHEAD): List<Long> {
    val today = campusDay(nowMs)
    return (0 until count).map { today + it }
}

data class CivilDate(val year: Int, val month: Int, val day: Int)

// Thuật toán days_from_civil / civil_from_days (Howard Hinnant), lịch Gregory
fun civilFromDays(epochDay: Long): CivilDate {
    val z = epochDay + 719_468
    val era = (if (z >= 0) z else z - 146_096) / 146_097
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    val y = yoe + era * 400 + if (m <= 2) 1 else 0
    return CivilDate(y.toInt(), m.toInt(), d.toInt())
}

fun daysFromCivil(year: Int, month: Int, day: Int): Long {
    val y = (if (month <= 2) year - 1 else year).toLong()
    val era = (if (y >= 0) y else y - 399) / 400
    val yoe = y - era * 400
    val mp = ((month + 9) % 12).toLong()
    val doy = (153 * mp + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146_097 + doe - 719_468
}

private val MONTH_NAMES = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)
private val WEEKDAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

private fun pad2(n: Int) = n.toString().padStart(2, '0')

/** 1970-01-01 là thứ Năm -> 0 = Monday ... 6 = Sunday. */
fun weekdayIndex(epochDay: Long): Int = (epochDay + 3).mod(7L).toInt()

/** "2026-12-20": dùng cho ?date= của API. */
fun dateParam(epochDay: Long): String {
    val c = civilFromDays(epochDay)
    return "${c.year.toString().padStart(4, '0')}-${pad2(c.month)}-${pad2(c.day)}"
}

/** "Sunday, December 20, 2026" */
fun dateLongLabel(epochDay: Long): String {
    val c = civilFromDays(epochDay)
    return "${WEEKDAY_NAMES[weekdayIndex(epochDay)]}, ${MONTH_NAMES[c.month - 1]} ${c.day}, ${c.year}"
}

/** "Dec 20, 2026" */
fun dateShortLabel(epochDay: Long): String {
    val c = civilFromDays(epochDay)
    return "${MONTH_NAMES[c.month - 1].take(3)} ${pad2(c.day)}, ${c.year}"
}

/** Nhãn ngắn cho bộ lọc: "Today", "Tomorrow", "Sun 20/12". */
fun dateChipLabel(epochDay: Long, today: Long): String = when (epochDay - today) {
    0L -> "Today"
    1L -> "Tomorrow"
    else -> {
        val c = civilFromDays(epochDay)
        "${WEEKDAY_NAMES[weekdayIndex(epochDay)].take(3)} ${pad2(c.day)}/${pad2(c.month)}"
    }
}

/** 570 -> "09:30" */
fun clockLabel(minuteOfDay: Int): String = "${pad2(minuteOfDay / 60)}:${pad2(minuteOfDay % 60)}"

/** "07:00:00" hoặc "07:00" -> 420; sai định dạng -> null */
fun parseClockMinutes(text: String?): Int? {
    val parts = text?.split(":") ?: return null
    if (parts.size !in 2..3) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..24 || m !in 0..59) return null
    return h * 60 + m
}

/** 90 -> "1h30m", 60 -> "1h", 30 -> "30m" */
fun durationLabel(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "${m}m"
        m == 0 -> "${h}h"
        else -> "${h}h${m}m"
    }
}

/** Ngày campus + giờ -> "2026-12-20T09:00:00+07:00" (định dạng B02 POST /api/bookings yêu cầu). */
fun toRfc3339(epochDay: Long, minuteOfDay: Int): String {
    // 24:00 của ngày D = 00:00 của ngày D + 1
    val day = epochDay + minuteOfDay / (24 * 60)
    val minute = minuteOfDay % (24 * 60)
    return "${dateParam(day)}T${clockLabel(minute)}:00+07:00"
}

private val API_TIME = Regex("""^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.\d+)?(Z|([+-])(\d{2}):(\d{2}))$""")

/** "2026-12-20T02:00:00Z" (hoặc có +07:00) -> epoch millis; sai định dạng -> null */
fun parseApiTime(text: String?): Long? {
    val g = API_TIME.matchEntire(text ?: return null)?.groupValues ?: return null
    val days = daysFromCivil(g[1].toInt(), g[2].toInt(), g[3].toInt())
    val local = days * DAY_MS + (g[4].toLong() * 3600 + g[5].toLong() * 60 + g[6].toLong()) * 1000
    val offsetMs = if (g[7] == "Z") 0L else {
        val sign = if (g[8] == "-") -1 else 1
        sign * (g[9].toLong() * 60 + g[10].toLong()) * MINUTE_MS
    }
    return local - offsetMs
}

// ---------------- Khung giờ trống / đã đặt ----------------

/** Còn trống trọn khoảng [startMs, endMs)? (nằm gọn trong một freeInterval của API B01) */
fun isRangeFree(free: List<TimeRange>, startMs: Long, endMs: Long): Boolean =
    startMs < endMs && free.any { it.startMs <= startMs && it.endMs >= endMs }

/**
 * Trạng thái từng ô 30 phút từ giờ mở cửa tới giờ đóng cửa của ngày [epochDay]:
 * APPROVED / PENDING nếu có lịch đè lên ô, FREE nếu còn trống trọn ô,
 * UNAVAILABLE nếu không đặt được (giờ đã qua, phòng ngừng hoạt động...).
 */
fun slotStates(
    epochDay: Long,
    openMinutes: Int,
    closeMinutes: Int,
    occupied: List<OccupiedRange>,
    free: List<TimeRange>,
): List<SlotState> = slotStarts(openMinutes, closeMinutes).map { minute ->
    val start = epochMsAt(epochDay, minute)
    val end = start + SLOT_MINUTES * MINUTE_MS
    val hits = occupied.filter { it.range.overlaps(start, end) }
    when {
        hits.any { !it.pending } -> SlotState.APPROVED
        hits.isNotEmpty() -> SlotState.PENDING
        isRangeFree(free, start, end) -> SlotState.FREE
        else -> SlotState.UNAVAILABLE
    }
}

/** Các mốc bắt đầu ô: 07:00, 07:30, ... (ô cuối kết thúc đúng giờ đóng cửa). */
fun slotStarts(openMinutes: Int, closeMinutes: Int): List<Int> =
    (openMinutes..closeMinutes - SLOT_MINUTES step SLOT_MINUTES).toList()

/** Giờ bắt đầu chọn được: còn trống ít nhất một ô 30 phút. */
fun isStartSelectable(epochDay: Long, startMinute: Int, free: List<TimeRange>): Boolean =
    isRangeFree(free, epochMsAt(epochDay, startMinute), epochMsAt(epochDay, startMinute + SLOT_MINUTES))

/** Các giờ kết thúc cho một giờ bắt đầu: +30 phút ... tối đa maxDuration, không quá giờ đóng cửa. */
fun endOptions(startMinute: Int, closeMinutes: Int, maxDurationMinutes: Int): List<Int> {
    val last = minOf(startMinute + maxDurationMinutes, closeMinutes)
    val first = startMinute + SLOT_MINUTES
    return if (first > last) emptyList() else (first..last step SLOT_MINUTES).toList()
}

/** Giờ kết thúc chọn được: cả khoảng [start, end) còn trống. */
fun isEndSelectable(epochDay: Long, startMinute: Int, endMinute: Int, free: List<TimeRange>): Boolean =
    isRangeFree(free, epochMsAt(epochDay, startMinute), epochMsAt(epochDay, endMinute))

/** Giờ kết thúc mặc định khi chọn giờ bắt đầu: dài nhất có thể, nhưng không quá [preferred] phút. */
fun defaultEnd(
    epochDay: Long,
    startMinute: Int,
    closeMinutes: Int,
    maxDurationMinutes: Int,
    free: List<TimeRange>,
    preferred: Int = 60,
): Int? = endOptions(startMinute, closeMinutes, maxDurationMinutes)
    .filter { it - startMinute <= preferred && isEndSelectable(epochDay, startMinute, it, free) }
    .maxOrNull()
