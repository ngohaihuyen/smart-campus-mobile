package com.example.smart_campus.ui.theme.screen_user

import androidx.compose.ui.graphics.Color
import com.example.smart_campus.model.dto.Facility
import java.text.Collator
import java.util.Locale

data class UserFacilityUiModel(
    val id: String,
    val name: String,
    val category: String,
    val capacity: Int,
    val location: String,
    val description: String,
    val isAvailableToday: Boolean = true,      // operationalStatus == ACTIVE
    val coverTint: Color = Color(0xFFD9E6E8),
    val teacherOnly: Boolean = false,          // accessPolicy == TEACHER_ONLY
    val statusNote: String? = null,            // lý do khi phòng UNAVAILABLE
    val photoVersion: String? = null,
)

// Nhãn bộ lọc trên màn Facilities
const val ALL_CATEGORIES = "All Spaces"
const val ANY_CAPACITY = "Any Capacity"
const val LARGE_CAPACITY = "50+ People"
const val LARGE_CAPACITY_MIN = 50
const val ALL_LOCATIONS = "All Locations"
const val ANY_DATE = "Any Date"
const val ANY_TIME = "Any Time"

enum class FacilitySort(val label: String) {
    NAME("Name A–Z"),
    CAPACITY("Largest first"),
}

private val COVER_TINTS = listOf(
    Color(0xFFD6E6E8),
    Color(0xFFDEE8E2),
    Color(0xFFE2E6EE),
    Color(0xFFEDE6DA),
)

/** facilities.type trong database (STUDY_ROOM, AUDITORIUM, LAB...) -> nhãn hiển thị. */
fun facilityTypeLabel(type: String): String = when (type.uppercase()) {
    "STUDY_ROOM" -> "Study Room"
    "AUDITORIUM" -> "Auditorium"
    "LAB" -> "Laboratory"
    // Loại mới do Admin thêm: "MEETING_ROOM" -> "Meeting Room"
    else -> type.lowercase().split('_', ' ').filter { it.isNotBlank() }
        .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
}

/** Lý do phòng ngừng hoạt động (unavailableReason / unavailableNote) -> dòng chữ hiển thị. */
fun unavailableLabel(reason: String?, note: String?): String {
    val title = when (reason) {
        "CLEANING" -> "Cleaning"
        "MAINTENANCE" -> "Maintenance"
        else -> "Unavailable"
    }
    return if (note.isNullOrBlank()) title else "$title: $note"
}

/** DTO từ API F01 -> model của màn hình. */
fun Facility.toUiModel(): UserFacilityUiModel {
    val active = operationalStatus == "ACTIVE"
    return UserFacilityUiModel(
        id = facilityId,
        photoVersion = photoVersion,
        name = name,
        category = facilityTypeLabel(type),
        capacity = capacity,
        location = location,
        description = description.orEmpty(),
        isAvailableToday = active,
        coverTint = COVER_TINTS[Math.floorMod(type.hashCode(), COVER_TINTS.size)],
        teacherOnly = accessPolicy == "TEACHER_ONLY",
        statusNote = if (active) null else unavailableLabel(unavailableReason, unavailableNote),
    )
}

/** Các lựa chọn của nút loại phòng: "All Spaces" + các loại có trong dữ liệu thật. */
fun categoryOptions(facilities: List<UserFacilityUiModel>): List<String> =
    listOf(ALL_CATEGORIES) + facilities.map { it.category }.distinct().sorted()

/** Các lựa chọn của nút địa điểm: "All Locations" + các địa điểm có trong dữ liệu thật. */
fun locationOptions(facilities: List<UserFacilityUiModel>): List<String> =
    listOf(ALL_LOCATIONS) + facilities.map { it.location }.filter { it.isNotBlank() }.distinct().sortedWith(VIETNAMESE_ORDER)

/**
 * Tìm kiếm + lọc + sắp xếp trên app (API F01 chỉ lọc type / operationalStatus).
 * [location]: chỉ giữ phòng ở địa điểm này. [freeIds]: != null -> chỉ giữ phòng còn trống
 * trong khung giờ người dùng chọn (kết quả từ FreeRoomsViewModel).
 */
fun filterFacilities(
    facilities: List<UserFacilityUiModel>,
    query: String,
    category: String,
    capacity: String,
    availableOnly: Boolean,
    sort: FacilitySort,
    location: String = ALL_LOCATIONS,
    freeIds: Set<String>? = null,
): List<UserFacilityUiModel> {
    val q = query.trim()
    val filtered = facilities.filter { item ->
        val matchesQuery = q.isEmpty() ||
            item.name.contains(q, ignoreCase = true) ||
            item.location.contains(q, ignoreCase = true) ||
            item.description.contains(q, ignoreCase = true) ||
            item.category.contains(q, ignoreCase = true)
        val matchesCategory = category == ALL_CATEGORIES || item.category.equals(category, ignoreCase = true)
        val matchesCapacity = capacity != LARGE_CAPACITY || item.capacity >= LARGE_CAPACITY_MIN
        val matchesAvailability = !availableOnly || item.isAvailableToday
        val matchesLocation = location == ALL_LOCATIONS || item.location == location
        val matchesFreeTime = freeIds == null || item.id in freeIds
        matchesQuery && matchesCategory && matchesCapacity && matchesAvailability && matchesLocation && matchesFreeTime
    }
    val byName = compareBy<UserFacilityUiModel, String>(VIETNAMESE_ORDER) { it.name }
    return when (sort) {
        FacilitySort.NAME -> filtered.sortedWith(byName)
        FacilitySort.CAPACITY -> filtered.sortedWith(compareByDescending<UserFacilityUiModel> { it.capacity }.then(byName))
    }
}

// So sánh tên theo tiếng Việt, không phân biệt hoa thường ("Ánh" đứng cạnh "Anh", không bị đẩy xuống cuối)
private val VIETNAMESE_ORDER: Comparator<String> =
    Collator.getInstance(Locale.forLanguageTag("vi")).apply { strength = Collator.SECONDARY }
        .let { collator -> Comparator { a, b -> collator.compare(a, b) } }
