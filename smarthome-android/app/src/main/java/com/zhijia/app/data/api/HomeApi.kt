package com.zhijia.app.data.api

import com.zhijia.app.data.api.model.Ack
import com.zhijia.app.data.api.model.CreateHomeRequest
import com.zhijia.app.data.api.model.HomeDetail
import com.zhijia.app.data.api.model.HomeListResponse
import com.zhijia.app.data.api.model.HomeSummary

interface HomeApi {
    suspend fun listHomes(accessToken: String): ApiResult<HomeListResponse>

    suspend fun createHome(accessToken: String, body: CreateHomeRequest): ApiResult<HomeSummary>

    suspend fun getHome(accessToken: String, homeId: String): ApiResult<HomeDetail>

    /**
     * 危险写。stepUpToken 放进 Header X-Step-Up-Token，purpose 必须是 step_up_delete_home。
     * 缺令牌时返回 step_up_required。
     */
    suspend fun deleteHome(
        accessToken: String,
        homeId: String,
        stepUpToken: String?,
    ): ApiResult<Ack>
}
