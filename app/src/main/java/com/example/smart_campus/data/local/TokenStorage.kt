package com.example.smart_campus.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.smart_campus.model.dto.User

/** lưu JWT + thông tin user, mã hóa bằng Android Keystore. Chỉ làm việc đọc/ghi, không có logic phiên. */
internal class TokenStorage(context: Context, private val serverAddress: () -> String) : SessionStorage {
    private val prefs: SharedPreferences = createPrefs(context.applicationContext)

    init {
        // Older builds kept only the JWT in plain text. Require one fresh login.
        context.deleteSharedPreferences("smart_campus_auth")
    }

    override fun save(session: SavedSession) {
        prefs.edit {
            putString(KEY_SERVER, serverAddress())
            putString(KEY_TOKEN, session.token)
            putLong(KEY_EXPIRES_AT, session.expiresAt)
            putString(KEY_USER_ID, session.user.id)
            putString(KEY_FULL_NAME, session.user.fullName)
            putString(KEY_EMAIL, session.user.email)
            putString(KEY_ROLE, session.user.role.name)
            putString(KEY_CREATED_AT, session.user.createdAt.toString())
        }
    }

    override fun read(): SavedSession? {
        return try {
            // Require a fresh login for legacy tokens and mismatched servers.
            if (prefs.getString(KEY_SERVER, null) != serverAddress()) return null
            val token = prefs.getString(KEY_TOKEN, null) ?: return null
            val user = User(
                prefs.getString(KEY_USER_ID, null) ?: return null,
                prefs.getString(KEY_FULL_NAME, null) ?: return null,
                prefs.getString(KEY_EMAIL, null) ?: return null,
                prefs.getString(KEY_ROLE, null) ?: return null,
                prefs.getString(KEY_CREATED_AT, null) ?: return null,
            ).toUserOrNull() ?: return null
            SavedSession(token, prefs.getLong(KEY_EXPIRES_AT, 0L), user)
        } catch (_: SecurityException) {
            null
        } catch (_: ClassCastException) {
            null
        }
    }

    override fun clear() = prefs.edit { clear() }

    private companion object {
        const val FILE = "smart_campus_session"
        const val KEY_SERVER = "server_address"
        const val KEY_TOKEN = "access_token"
        const val KEY_EXPIRES_AT = "expires_at_millis"
        const val KEY_USER_ID = "user_id"
        const val KEY_FULL_NAME = "full_name"
        const val KEY_EMAIL = "email"
        const val KEY_ROLE = "role"
        const val KEY_CREATED_AT = "created_at"

        fun createPrefs(context: Context): SharedPreferences {
            fun build(): SharedPreferences {
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                return EncryptedSharedPreferences.create(
                    context, FILE, masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            }
            // Keystore hỏng (đổi máy, restore backup...) -> xóa file cũ và tạo lại, user chỉ cần đăng nhập lại
            return try {
                build()
            } catch (e: Exception) {
                context.deleteSharedPreferences(FILE)
                build()
            }
        }
    }
}
