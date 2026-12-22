package com.example.smart_campus.data.local

import com.example.smart_campus.data.repository.AuthRepository
import com.example.smart_campus.data.repository.ApiException
import com.example.smart_campus.data.repository.BookingRepository
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.dto.AuthResponse
import com.example.smart_campus.model.dto.LoginRequest
import com.example.smart_campus.model.dto.User
import com.example.smart_campus.model.network.ApiService
import com.example.smart_campus.model.network.AuthInterceptor
import com.google.gson.Gson
import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class SessionTest {
    private class MemoryStorage : SessionStorage {
        var saved: SavedSession? = null
        override fun read() = saved
        override fun save(session: SavedSession) { saved = session }
        override fun clear() { saved = null }
    }

    private var now = 1_000L
    private val storage = MemoryStorage()
    private fun restart() = SessionManager(storage) { now }
    private val sessions = restart()
    private val student = User("1", "Nguyễn An", "student1@example.test", "STUDENT", "2026-01-01T10:00:00Z")
    private val login = AuthResponse("test-token", "Bearer", 60, student)

    // Exercise Retrofit's real DTO conversion and auth interceptor without a running backend.
    private fun api(manager: SessionManager, answer: (Request) -> Pair<Int, String>): ApiService {
        val client = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(manager))
            .addInterceptor { chain ->
                val request = chain.request()
                val (status, json) = answer(request)
                Response.Builder().request(request).code(status).message("test")
                    .protocol(Protocol.HTTP_1_1)
                    .body(json.toResponseBody("application/json".toMediaType())).build()
            }
            .build()
        return Retrofit.Builder().baseUrl("https://campus.example.test/api/")
            .client(client).addConverterFactory(GsonConverterFactory.create())
            .build().create(ApiService::class.java)
    }

    @Test
    fun loginPersistsIdentityAndLogoutClearsSession() = runBlocking {
        val api = api(sessions) {
            assertEquals("/api/auth/login", it.url.encodedPath)
            assertNull(it.header("Authorization"))
            200 to """{"success":true,"data":{"accessToken":"jwt","tokenType":"Bearer","expiresIn":60,
                "user":{"userId":"1","fullName":"Nguyễn An","email":"student1@example.test",
                "role":"STUDENT","createdAt":"2026-01-01T10:00:00Z"}}}"""
        }
        val repository = AuthRepository(api, sessions)
        val user = repository.login(student.email, "test").getOrThrow()
        assertEquals(student.fullName, user.fullName)
        assertEquals(Role.STUDENT, user.role)
        assertEquals(user, storage.saved?.user)
        assertEquals(SessionState.LoggedIn(user), repository.session.value)
        assertEquals(60_000L, repository.remainingMillis())
        repository.logout()
        assertNull(storage.saved)
        assertNull(sessions.currentSession())
        assertEquals(SessionState.LoggedOut, restart().state.value)
    }

    @Test
    fun restoreChecksCurrentProfileAndDoesNotRenewToken() = runBlocking {
        sessions.saveLogin(login)
        now += 20_000
        val restored = restart()
        assertEquals(SessionState.Checking, restored.state.value)
        val api = api(restored) {
            assertEquals("/api/auth/me", it.url.encodedPath)
            assertEquals("Bearer test-token", it.header("Authorization"))
            200 to """{"success":true,"data":{"userId":"1","fullName":"New Name","email":"new@example.test",
                "role":"ADMIN","createdAt":"2026-01-01T10:00:00Z"}}"""
        }
        AuthRepository(api, restored).restore()
        val user = (restored.state.value as SessionState.LoggedIn).user
        assertEquals(Role.ADMIN, user.role)
        assertEquals("New Name", user.fullName)
        assertEquals("new@example.test", user.email)
        assertEquals(user, storage.saved?.user)
        assertEquals(40_000L, restored.remainingMillis())
    }

    @Test
    fun offlineRestoreCanRetryWithoutShowingCachedAccount() = runBlocking {
        sessions.saveLogin(login)
        val restored = restart()
        AuthRepository(api(restored) { throw IOException("offline") }, restored).restore()
        assertEquals(SessionState.CheckFailed, restored.state.value)
        assertNotNull(storage.saved)
        AuthRepository(api(restored) { 503 to "{}" }, restored).restore()
        assertEquals(SessionState.CheckFailed, restored.state.value)
        val api = api(restored) {
            200 to """{"success":true,"data":{"userId":"1","fullName":"Teacher","email":"teacher@example.test",
                "role":"TEACHER","createdAt":"2026-01-01T10:00:00Z"}}"""
        }
        AuthRepository(api, restored).restore()
        assertEquals(Role.TEACHER, (restored.state.value as SessionState.LoggedIn).user.role)
    }

    @Test
    fun reopeningWhileProcessIsAliveRechecksPermissions() = runBlocking {
        sessions.saveLogin(login.copy(user = student.copy(role = "ADMIN")))
        val api = api(sessions) {
            assertEquals(SessionState.Checking, sessions.state.value)
            200 to """{"success":true,"data":{"userId":"1","fullName":"Nguyễn An","email":"student1@example.test",
                "role":"STUDENT","createdAt":"2026-01-01T10:00:00Z"}}"""
        }
        AuthRepository(api, sessions).restore()
        assertEquals(Role.STUDENT, (sessions.state.value as SessionState.LoggedIn).user.role)
    }

    @Test
    fun timerExpiresSessionEvenWithoutAnotherRequest() {
        sessions.saveLogin(login)
        now += 59_999
        assertEquals(1L, sessions.remainingMillis())
        now++
        assertEquals(0L, sessions.remainingMillis())
        assertEquals(SessionState.LoggedOut, sessions.state.value)
        assertNull(storage.saved)
    }

    @Test
    fun expiredSessionIsClearedOnColdStart() {
        sessions.saveLogin(login)
        now += 60_000
        assertEquals(SessionState.LoggedOut, restart().state.value)
        assertNull(storage.saved)
    }

    @Test
    fun expiredSessionIsNeverSent() = runBlocking {
        sessions.saveLogin(login)
        now += 60_000
        api(sessions) {
            assertNull(it.header("Authorization"))
            401 to "{}"
        }.getFacilities()
        assertEquals(SessionState.LoggedOut, sessions.state.value)
        assertNull(storage.saved)
    }

    @Test
    fun onlyUnauthorizedProtectedRequestEndsSession() = runBlocking {
        sessions.saveLogin(login)
        val api = api(sessions) {
            when (it.url.encodedPath) {
                "/api/auth/login", "/api/health" -> {
                    assertNull(it.header("Authorization"))
                    401 to """{"success":false,"message":"invalid"}"""
                }
                "/api/facilities" -> 403 to "{}"
                else -> {
                    assertEquals("Bearer test-token", it.header("Authorization"))
                    401 to "{}"
                }
            }
        }
        assertTrue(AuthRepository(api, sessions).login(student.email, "wrong").isFailure)
        api.checkHealth()
        api.getFacilities()
        assertTrue(sessions.state.value is SessionState.LoggedIn)
        api.getMyBookings()
        assertEquals(SessionState.LoggedOut, sessions.state.value)
        assertNull(storage.saved)
    }

    @Test
    fun delayedUnauthorizedResponseCannotLogOutNewAccount() = runBlocking {
        sessions.saveLogin(login)
        api(sessions) {
            sessions.logout()
            sessions.saveLogin(login.copy(accessToken = "new", user = student.copy(userId = "2")))
            401 to "{}"
        }.getFacilities()
        assertEquals("2", (sessions.state.value as SessionState.LoggedIn).user.id)
        assertEquals("new", storage.saved?.token)
    }

    @Test
    fun logoutDuringVerificationCannotRestoreOldAccount() {
        sessions.saveLogin(login)
        val restored = restart()
        val checking = checkNotNull(restored.pendingCheck())
        restored.logout()
        restored.verified(checking, student)
        assertEquals(SessionState.LoggedOut, restored.state.value)
        assertNull(storage.saved)
    }

    @Test
    fun mismatchedIdentityAndRevokedTokenBothRequireLogin() = runBlocking {
        sessions.saveLogin(login)
        val restored = restart()
        restored.verified(checkNotNull(restored.pendingCheck()), student.copy(userId = "2"))
        assertEquals(SessionState.LoggedOut, restored.state.value)
        restored.saveLogin(login)
        val reopened = restart()
        AuthRepository(api(reopened) { 401 to "{}" }, reopened).restore()
        assertEquals(SessionState.LoggedOut, reopened.state.value)
        assertNull(storage.saved)
    }

    @Test
    fun bookingConflictDoesNotRetryOrSignOutTheUser() = runBlocking {
        sessions.saveLogin(login)
        var writes = 0
        val api = api(sessions) { req ->
            assertEquals("POST", req.method)
            assertEquals("/api/bookings", req.url.encodedPath)
            writes++
            409 to """{"success":false,"message":"Trùng thời gian","data":null,
                "error":{"code":"BOOKING_CONFLICT","conflicts":[{"startTime":"2030-01-15T02:00:00Z",
                "endTime":"2030-01-15T03:00:00Z","status":"PENDING"}]}}"""
        }
        val result = BookingRepository(api).createBooking("1", "2030-01-15T02:00:00Z", "2030-01-15T03:00:00Z", "Study")
        val error = result.exceptionOrNull() as ApiException
        assertEquals(409, error.httpCode)
        assertEquals(BookingRepository.CONFLICT, error.code)
        assertEquals("Trùng thời gian", error.message)
        assertEquals(1, writes)
        assertTrue(sessions.state.value is SessionState.LoggedIn)
    }

    @Test
    fun normalizesInputAndRejectsUnexpectedLoginIdentity() = runBlocking {
        var calls = 0
        val api = api(sessions) { request ->
            calls++
            val buffer = okio.Buffer()
            request.body!!.writeTo(buffer)
            assertEquals(student.email, Gson().fromJson(buffer.readUtf8(), LoginRequest::class.java).email)
            200 to """{"success":true,"data":{"accessToken":"jwt","tokenType":"Bearer","expiresIn":60,
                "user":{"userId":"4","fullName":"Admin","email":"admin@example.test",
                "role":"ADMIN","createdAt":"2026-01-01T10:00:00Z"}}}"""
        }
        val repository = AuthRepository(api, sessions)
        assertTrue(repository.login("a..b@example.test", "test").isFailure)
        assertEquals(0, calls)
        assertTrue(repository.login(" Student1@EXAMPLE.Test ", "test").isFailure)
        assertEquals(1, calls)
        assertNull(storage.saved)
    }

    @Test
    fun domainHintsCanBeMissingWithoutBlockingLogin() = runBlocking {
        val api = api(sessions) { request ->
            assertNull(request.header("Authorization"))
            200 to """{"success":true,"data":{"allowedEmailDomains":["usth.edu.vn","example.test"]}}"""
        }
        assertEquals(listOf("usth.edu.vn", "example.test"), AuthRepository(api, sessions).emailDomains())
        val oldApi = api(sessions) { 200 to """{"success":true,"data":{}}""" }
        assertTrue(AuthRepository(oldApi, sessions).emailDomains().isEmpty())
        val offline = api(sessions) { throw IOException("offline") }
        assertTrue(AuthRepository(offline, sessions).emailDomains().isEmpty())
    }

    @Test
    fun invalidProfileCannotRestoreAccess() {
        for (profile in listOf(student.copy(role = "STAFF"), student.copy(email = "invalid"))) {
            sessions.saveLogin(login)
            sessions.verified(checkNotNull(sessions.pendingCheck()), profile)
            assertEquals(SessionState.LoggedOut, sessions.state.value)
            assertNull(storage.saved)
        }
    }

    @Test
    fun incompleteOrInvalidLoginIsNeverPersisted() = runBlocking {
        assertNull(sessions.saveLogin(login.copy(expiresIn = 0)))
        assertNull(sessions.saveLogin(login.copy(expiresIn = Long.MAX_VALUE)))
        assertNull(sessions.saveLogin(login.copy(accessToken = "")))
        assertNull(sessions.saveLogin(login.copy(user = student.copy(role = "OTHER"))))
        assertNull(sessions.saveLogin(login.copy(user = student.copy(createdAt = "invalid"))))
        val api = api(sessions) { 200 to """{"success":true,"data":{"user":{}}}""" }
        assertTrue(AuthRepository(api, sessions).login(student.email, "test").isFailure)
        assertEquals(SessionState.LoggedOut, sessions.state.value)
        assertNull(storage.saved)
    }
}
