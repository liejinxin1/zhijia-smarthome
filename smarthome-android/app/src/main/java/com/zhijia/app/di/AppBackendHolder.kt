package com.zhijia.app.di

import com.zhijia.app.data.api.AuthApi
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.HomeApi
import com.zhijia.app.data.api.remote.RemoteZhijiaApi
import com.zhijia.app.data.lab.DebugBackendPreferences
import com.zhijia.app.data.session.SessionApis
import com.zhijia.app.data.session.UnauthorizedNotifier

/**
 * 可热切换的 Auth / Home / Commissioning 实例。App 接实验室改宿主机 / 端口后立即 [rebuild]。
 */
class AppBackendHolder(
    private val debugBackend: DebugBackendPreferences,
    private var unauthorizedNotifier: UnauthorizedNotifier? = null,
) : SessionApis {
    lateinit var auth: AuthApi
        private set
    lateinit var home: HomeApi
        private set
    override val authApi: AuthApi get() = auth
    override val homeApi: HomeApi get() = home
    lateinit var commissioning: CommissioningApi
        private set

    init {
        rebuild()
    }

    fun attachUnauthorizedNotifier(notifier: UnauthorizedNotifier) {
        unauthorizedNotifier = notifier
        rebuild()
    }

    fun rebuild() {
        val remote = RemoteZhijiaApi(debugBackend.apiBaseUrl(), unauthorizedNotifier)
        auth = remote
        home = remote
        commissioning = remote
    }
}