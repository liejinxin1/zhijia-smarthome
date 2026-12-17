package com.zhijia.app.di

import com.zhijia.app.data.api.AuthApi
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.api.HomeApi
import com.zhijia.app.data.api.mock.MockBackend
import com.zhijia.app.data.api.mock.MockCommissioning
import com.zhijia.app.data.api.remote.RemoteZhijiaApi
import com.zhijia.app.data.lab.DebugBackendPreferences
import com.zhijia.app.data.provision.DeviceCatalog
import com.zhijia.app.data.provision.FakeEventBus
import com.zhijia.app.data.session.SessionApis
import com.zhijia.app.data.session.UnauthorizedNotifier

/**
 * 可热切换的 Auth / Home / Commissioning 实例。App 接实验室改宿主机 / 端口或 Mock 切换后立即 [rebuild]。
 */
class AppBackendHolder(
    private val debugBackend: DebugBackendPreferences,
    private val mockBackend: MockBackend,
    private val catalog: DeviceCatalog,
    private val lifecycleBus: FakeEventBus,
    private var unauthorizedNotifier: UnauthorizedNotifier? = null,
) : SessionApis {
    private var remoteApi: RemoteZhijiaApi? = null
    private var mockCommissioning: MockCommissioning? = null

    var auth: AuthApi = mockBackend
        private set
    var home: HomeApi = mockBackend
        private set
    override val authApi: AuthApi get() = auth
    override val homeApi: HomeApi get() = home
    var commissioning: CommissioningApi = createMockCommissioning()
        private set

    init {
        rebuild()
    }

    fun attachUnauthorizedNotifier(notifier: UnauthorizedNotifier) {
        unauthorizedNotifier = notifier
        rebuild()
    }

    fun rebuild() {
        if (debugBackend.usesBuiltInMock()) {
            auth = mockBackend
            home = mockBackend
            commissioning = createMockCommissioning()
            remoteApi = null
        } else {
            val remote = RemoteZhijiaApi(debugBackend.apiBaseUrl(), unauthorizedNotifier)
            remoteApi = remote
            auth = remote
            home = remote
            commissioning = remote
        }
    }

    private fun createMockCommissioning(): MockCommissioning {
        val existing = mockCommissioning
        if (existing != null) return existing
        return MockCommissioning(mockBackend, catalog, lifecycleBus, probeDelayMs = 1_200).also {
            mockCommissioning = it
        }
    }
}
