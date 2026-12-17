package com.zhijia.app.data.settings

import com.zhijia.app.data.api.ApiError
import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.model.SessionListResponse
import com.zhijia.app.data.session.AuthSession

class AccountRepository(private val session: AuthSession) {
    suspend fun listSessions(): ApiResult<SessionListResponse> = session.listSessions()

    suspend fun revokeSession(sessionId: String) = session.revokeSession(sessionId)

    suspend fun logout() {
        session.logout()
    }

    fun signOutIfUnauthorized(error: ApiError) {
        session.signOutIfUnauthorized(error)
    }

    fun isInHome(): Boolean =
        session.phase.value is com.zhijia.app.data.session.AppPhase.InHome
}