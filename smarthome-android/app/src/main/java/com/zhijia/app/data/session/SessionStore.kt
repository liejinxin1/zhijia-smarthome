package com.zhijia.app.data.session

import android.content.Context
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

data class StoredSession(
    val accessToken: String,
    val accessExpiresAtMs: Long,
    val refreshToken: String,
    val refreshExpiresAtMs: Long,
    val sessionId: String,
    val userId: String,
    val phone: String?,
    val email: String?,
    val selectedHomeId: String?,
    val selectedHomeName: String?,
) {
    fun accountLabel(): String = phone ?: email ?: userId

    fun accessStillValid(nowMs: Long): Boolean = accessExpiresAtMs - SKEW_MS > nowMs

    fun refreshStillValid(nowMs: Long): Boolean = refreshExpiresAtMs > nowMs

    override fun toString(): String = "StoredSession(sessionId=$sessionId, userId=$userId)"

    private companion object {
        const val SKEW_MS = 30_000L
    }
}

interface SessionStore {
    fun read(): StoredSession?

    fun write(session: StoredSession): Boolean

    fun clear()
}

/**
 * 令牌放在 Keystore 主密钥保护的 EncryptedSharedPreferences 里。
 * 读写失败时当作没有会话，不把令牌写进日志。
 */
class EncryptedSessionStore(context: Context) : SessionStore {
    private val appContext = context.applicationContext

    override fun read(): StoredSession? {
        val prefs = prefs() ?: return null
        val access = prefs.getString(KEY_ACCESS, null) ?: return null
        val refresh = prefs.getString(KEY_REFRESH, null) ?: return null
        val sessionId = prefs.getString(KEY_SESSION, null) ?: return null
        val userId = prefs.getString(KEY_USER, null) ?: return null
        return StoredSession(
            accessToken = access,
            accessExpiresAtMs = prefs.getLong(KEY_ACCESS_EXP, 0L),
            refreshToken = refresh,
            refreshExpiresAtMs = prefs.getLong(KEY_REFRESH_EXP, 0L),
            sessionId = sessionId,
            userId = userId,
            phone = prefs.getString(KEY_PHONE, null),
            email = prefs.getString(KEY_EMAIL, null),
            selectedHomeId = prefs.getString(KEY_HOME, null),
            selectedHomeName = prefs.getString(KEY_HOME_NAME, null),
        )
    }

    override fun write(session: StoredSession): Boolean {
        val prefs = prefs() ?: return false
        return prefs.edit()
            .putString(KEY_ACCESS, session.accessToken)
            .putLong(KEY_ACCESS_EXP, session.accessExpiresAtMs)
            .putString(KEY_REFRESH, session.refreshToken)
            .putLong(KEY_REFRESH_EXP, session.refreshExpiresAtMs)
            .putString(KEY_SESSION, session.sessionId)
            .putString(KEY_USER, session.userId)
            .putString(KEY_PHONE, session.phone)
            .putString(KEY_EMAIL, session.email)
            .putString(KEY_HOME, session.selectedHomeId)
            .putString(KEY_HOME_NAME, session.selectedHomeName)
            .commit()
    }

    override fun clear() {
        prefs()?.edit()?.clear()?.commit()
    }

    @Suppress("DEPRECATION")
    private fun prefs() = try {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (error: Exception) {
        Log.e(TAG, "keystore prefs unavailable: ${error.javaClass.simpleName}")
        null
    }

    private companion object {
        const val TAG = "ZhijiaSession"
        const val FILE_NAME = "zhijia_session"
        const val KEY_ACCESS = "access_token"
        const val KEY_ACCESS_EXP = "access_expires_at"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_REFRESH_EXP = "refresh_expires_at"
        const val KEY_SESSION = "session_id"
        const val KEY_USER = "user_id"
        const val KEY_PHONE = "phone"
        const val KEY_EMAIL = "email"
        const val KEY_HOME = "home_id"
        const val KEY_HOME_NAME = "home_name"
    }
}
