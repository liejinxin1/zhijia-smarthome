package com.zhijia.app.data.auth

import com.zhijia.app.data.api.ApiResult
import com.zhijia.app.data.api.model.HomeSummary
import com.zhijia.app.data.session.AuthSession

class CreateHomeRepository(private val session: AuthSession) {
    suspend fun createHome(name: String): ApiResult<HomeSummary> = session.createHome(name)

    suspend fun logout() {
        session.logout()
    }
}