package com.example.smart_campus.ui.theme.screen_user

import com.example.smart_campus.model.dto.Facility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FacilityListLogicTest {

    // 5 phòng giống database/seed.sql
    private fun dto(
        id: String, name: String, type: String, capacity: Int, access: String, status: String,
        reason: String? = null, note: String? = null, description: String? = null,
    ) = Facility(
        facilityId = id, name = name, type = type, location = "Tầng 1, nhà A", capacity = capacity,
        description = description, accessPolicy = access, operationalStatus = status,
        unavailableReason = reason, unavailableNote = note,
        createdAt = "2030-01-14T01:00:00Z", updatedAt = "2030-01-14T01:00:00Z",
    )

    private val seed = listOf(
        dto("1", "Phòng tự học A101", "STUDY_ROOM", 30, "ALL", "ACTIVE", description = "Phòng học nhóm"),
        dto("2", "Hội trường B201", "AUDITORIUM", 120, "TEACHER_ONLY", "ACTIVE", description = "Phòng tổ chức sự kiện và kỳ thi"),
        dto("3", "Phòng tự học A102", "STUDY_ROOM", 20, "ALL", "UNAVAILABLE", "CLEANING", "Đang dọn phòng"),
        dto("4", "Phòng thí nghiệm C301", "LAB", 25, "TEACHER_ONLY", "UNAVAILABLE", "MAINTENANCE", "Bảo trì định kỳ"),
        dto("5", "Phòng tự học A103", "STUDY_ROOM", 15, "ALL", "UNAVAILABLE", "OTHER", "Tạm đóng để kiểm kê"),
    ).map { it.toUiModel() }

    private fun names(list: List<UserFacilityUiModel>) = list.map { it.name }

    @Test
    fun `toUiModel - chuyen dung cac truong`() {
        val hall = seed[1]
        assertEquals("2", hall.id)
        assertEquals("Hội trường B201", hall.name)
        assertEquals("Auditorium", hall.category)
        assertEquals(120, hall.capacity)
        assertEquals("Phòng tổ chức sự kiện và kỳ thi", hall.description)
        assertTrue(hall.isAvailableToday)
        assertTrue(hall.teacherOnly)
        assertNull(hall.statusNote)
    }

    @Test
    fun `toUiModel - phong UNAVAILABLE co ly do, description null thanh chuoi rong`() {
        val lab = seed[3]
        assertFalse(lab.isAvailableToday)
        assertEquals("Maintenance: Bảo trì định kỳ", lab.statusNote)
        assertEquals("", lab.description)
        assertEquals("Unavailable: Tạm đóng để kiểm kê", seed[4].statusNote)
    }

    @Test
    fun `nhan loai phong - loai co san va loai moi Admin them`() {
        assertEquals("Study Room", facilityTypeLabel("STUDY_ROOM"))
        assertEquals("Laboratory", facilityTypeLabel("LAB"))
        assertEquals("Meeting Room", facilityTypeLabel("MEETING_ROOM"))
    }

    @Test
    fun `categoryOptions - All Spaces truoc, roi cac loai co that, khong trung`() {
        assertEquals(listOf("All Spaces", "Auditorium", "Laboratory", "Study Room"), categoryOptions(seed))
    }

    @Test
    fun `mac dinh Available Today - chi phong ACTIVE, sap xep theo ten`() {
        val result = filterFacilities(seed, "", ALL_CATEGORIES, ANY_CAPACITY, availableOnly = true, sort = FacilitySort.NAME)
        assertEquals(listOf("Hội trường B201", "Phòng tự học A101"), names(result))
    }

    @Test
    fun `tat Available Today - hien ca 5 phong`() {
        val result = filterFacilities(seed, "", ALL_CATEGORIES, ANY_CAPACITY, availableOnly = false, sort = FacilitySort.NAME)
        assertEquals(5, result.size)
    }

    @Test
    fun `tim kiem theo ten, vi tri, mo ta - khong phan biet hoa thuong`() {
        fun search(q: String) = names(filterFacilities(seed, q, ALL_CATEGORIES, ANY_CAPACITY, false, FacilitySort.NAME))
        assertEquals(listOf("Phòng thí nghiệm C301"), search("c301"))
        assertEquals(listOf("Hội trường B201"), search("sự kiện"))
        assertEquals(5, search("nhà a").size)
        assertEquals(emptyList<String>(), search("không có"))
    }

    @Test
    fun `loc theo loai phong`() {
        val result = filterFacilities(seed, "", "Study Room", ANY_CAPACITY, false, FacilitySort.NAME)
        assertEquals(listOf("Phòng tự học A101", "Phòng tự học A102", "Phòng tự học A103"), names(result))
    }

    @Test
    fun `loc 50+ People`() {
        val result = filterFacilities(seed, "", ALL_CATEGORIES, LARGE_CAPACITY, false, FacilitySort.NAME)
        assertEquals(listOf("Hội trường B201"), names(result))
    }

    @Test
    fun `loc phong trong ket hop dia diem loai phong suc chua va sap xep`() {
        val hall = seed[1]
        val rooms = listOf(
            hall,
            hall.copy(id = "6", capacity = 80),
            hall.copy(id = "7", capacity = 150),
            hall.copy(id = "8", location = "Nhà B"),
            hall.copy(id = "9", category = "Laboratory"),
            hall.copy(id = "10", capacity = 30),
        )
        val result = filterFacilities(
            rooms, "", hall.category, LARGE_CAPACITY, true, FacilitySort.CAPACITY,
            location = hall.location, freeIds = setOf("6", "7", "8", "9", "10"),
        )
        assertEquals(listOf("7", "6"), result.map { it.id })
    }

    @Test
    fun `khong co phong trong khac voi chua chon khung gio`() {
        fun rooms(freeIds: Set<String>?) = filterFacilities(
            seed, "", ALL_CATEGORIES, ANY_CAPACITY, true, FacilitySort.NAME, freeIds = freeIds,
        )
        assertTrue(rooms(emptySet()).isEmpty())
        assertEquals(2, rooms(null).size)
    }

    @Test
    fun `sap xep suc chua giam dan`() {
        val result = filterFacilities(seed, "", ALL_CATEGORIES, ANY_CAPACITY, false, FacilitySort.CAPACITY)
        assertEquals(listOf(120, 30, 25, 20, 15), result.map { it.capacity })
    }

    @Test
    fun `sap xep ten tieng Viet - chu co dau khong bi day xuong cuoi`() {
        val list = listOf("Zeta", "Ánh Dương", "Anh Đào", "Bình Minh").mapIndexed { i, n ->
            UserFacilityUiModel(id = "$i", name = n, category = "Study Room", capacity = 10, location = "", description = "")
        }
        val result = filterFacilities(list, "", ALL_CATEGORIES, ANY_CAPACITY, false, FacilitySort.NAME)
        assertEquals("Zeta", result.last().name)
        assertTrue(names(result).indexOf("Ánh Dương") < names(result).indexOf("Bình Minh"))
    }
}
