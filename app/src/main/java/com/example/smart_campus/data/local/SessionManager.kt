package com.example.smart_campus.data.local

import com.example.smart_campus.model.normalizeAccountEmail
import com.example.smart_campus.model.Role
import com.example.smart_campus.model.User
import com.example.smart_campus.model.dto.AuthResponse
import com.example.smart_campus.model.dto.User as ApiUser
import java.time.Instant
import java.time.format.DateTimeParseException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SessionState {
    data object LoggedOut : SessionState
    data object Checking : SessionState
    data object CheckFailed : SessionState
    data class LoggedIn(val user: User) : SessionState
}

// Keep credentials out of UI state and generated data-class toString().
internal class SavedSession(val token: String, val expiresAt: Long, val user: User)

internal interface SessionStorage {
    fun read(): SavedSession?
    fun save(session: SavedSession)
    fun clear()
}

// Gson can return null fields even when the Kotlin DTO declares them non-null.
internal fun ApiUser?.toUserOrNull(): User? {
    if (this == null || userId.isNullOrBlank() || fullName.isNullOrBlank() ||
        createdAt.isNullOrBlank()) return null
    val address = normalizeAccountEmail(email) ?: return null
    val role = Role.from(this.role)
    if (role == Role.UNKNOWN) return null
    val created = try {
        Instant.parse(createdAt)
    } catch (_: DateTimeParseException) {
        return null
    }
    return User(userId, fullName, address, role, created)
}

/** One session per process. OkHttp and the UI can call this from different threads. */
class SessionManager internal constructor(
    private val storage: SessionStorage,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private var current = storage.read()?.takeIf { it.expiresAt > now() && it.token.isNotBlank() }
    private val _state = MutableStateFlow<SessionState>(
        if (current == null) SessionState.LoggedOut else SessionState.Checking
    )
    val state: StateFlow<SessionState> = _state.asStateFlow()

    init {
        if (current == null) storage.clear()
    }

    @Synchronized
    fun saveLogin(auth: AuthResponse): User? {
        val user = auth.user.toUserOrNull() ?: return null
        val start = now()
        if (!auth.tokenType.equals("Bearer", ignoreCase = true) || auth.accessToken.isNullOrBlank() ||
            auth.accessToken.any { it.code !in 33..126 } ||
            auth.expiresIn !in 1..((Long.MAX_VALUE - start) / 1000L)) return null
        activate(SavedSession(auth.accessToken, start + auth.expiresIn * 1000L, user))
        return user
    }

    private fun activate(session: SavedSession) {
        storage.save(session)
        current = session
        _state.value = SessionState.LoggedIn(session.user)
    }

    @Synchronized
    internal fun currentSession(): SavedSession? {
        return if (remainingMillis() > 0) current else null
    }

    @Synchronized
    fun remainingMillis(): Long {
        val saved = current ?: return 0
        val remaining = saved.expiresAt - now()
        if (remaining <= 0) logout()
        return remaining.coerceAtLeast(0)
    }

    @Synchronized
    internal fun pendingCheck(): SavedSession? {
        // A fresh Activity can reuse a still-running process. Check that session too.
        val saved = currentSession() ?: return null
        _state.value = SessionState.Checking
        return saved
    }

    @Synchronized
    internal fun verified(saved: SavedSession, profile: ApiUser?) {
        if (currentSession() !== saved) return
        val user = profile.toUserOrNull()
        if (user == null || user.id != saved.user.id) {
            logout()
            return
        }
        // /auth/me refreshes identity and role, never the JWT lifetime.
        activate(SavedSession(saved.token, saved.expiresAt, user))
    }

    @Synchronized
    internal fun checkFailed(saved: SavedSession) {
        if (currentSession() === saved) _state.value = SessionState.CheckFailed
    }

    @Synchronized
    internal fun onUnauthorized(sent: SavedSession) {
        // A delayed 401 for a previous account must not log out a new session.
        if (current === sent) logout()
    }

    @Synchronized
    fun logout() {
        current = null
        storage.clear()
        _state.value = SessionState.LoggedOut
    }
}
