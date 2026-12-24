package com.example.smart_campus.model.network

import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.Assert.*
import org.junit.Test

class CampusServerTest {
    @Test fun acceptsPrivateIpAndBackendConsoleUrls() {
        assertEquals("http://192.168.1.5:3000/api/", campusUrl(" 192.168.1.5 ")?.toString())
        assertEquals("172.16.0.2:8080", campusUrl("http://172.16.0.2:8080/api")?.address)
        assertEquals("10.1.0.2:80", campusUrl("10.1.0.2:80/api/")?.address)
        assertEquals(EMULATOR_SERVER, campusUrl(EMULATOR_SERVER)?.address)
    }

    @Test fun rejectsInvalidOrNonLocalDestinations() {
        listOf("", "example.com", "8.8.8.8", "172.32.0.1", "192.168.1.256", "10.0.00.2",
            "10.0.0.1:65536", "10.0.0.1:0", "http://user@10.0.0.1/api",
            "10.0.0.1/api?x=1", "10.0.0.1/wrong", "10.0.0.1#test").forEach {
            assertNull(it, campusUrl(it))
        }
    }

    @Test fun switchingKeepsExistingRequestsIntactAndPersistsAcrossRestarts() = runBlocking {
        var saved: String? = null
        val server = CampusServer(null, { saved = it }) { true }
        val request = Request.Builder().url("http://10.0.2.2:3000/api/facilities/2/photo?size=cover").build()
        val old = server.route(request)
        assertTrue(server.connect(requireNotNull(campusUrl("192.168.2.8:8080"))) { true })
        assertEquals("192.168.2.8:8080", saved)
        assertEquals(request.url, old.url)
        assertEquals("http://192.168.2.8:8080/api/facilities/2/photo?size=cover",
            server.route(request).url.toString())
        assertEquals(server.url.value, CampusServer(saved, {}).url.value)
    }

    @Test fun failedProbeOrSessionChangeLeavesThePreviousServerInPlace() = runBlocking {
        val next = requireNotNull(campusUrl("10.0.0.2"))
        var allowed = true
        val server = CampusServer(null, { fail("Should not persist") }) {
            allowed = false
            true
        }
        assertFalse(server.connect(next) { false })
        assertTrue(allowed)
        assertFalse(server.connect(next) { allowed })
        assertEquals(EMULATOR_SERVER, server.url.value.address)
        val offline = CampusServer("bad", { fail("Should not persist") }) { false }
        assertFalse(offline.connect(next) { true })
        assertEquals(EMULATOR_SERVER, offline.url.value.address)
    }
}
