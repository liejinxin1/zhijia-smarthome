package com.zhijia.app.di

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.zhijia.app.data.api.CommissioningApi
import com.zhijia.app.data.lab.DebugBackendPreferences
import com.zhijia.app.data.lab.DeviceMqttStateHub
import com.zhijia.app.data.lab.LabBehaviorClient
import com.zhijia.app.data.lab.LabDiscoverableStore
import com.zhijia.app.data.deviceprogram.AppRole
import com.zhijia.app.data.deviceprogram.AppRolePreferences
import com.zhijia.app.data.deviceprogram.BleDirectRepository
import com.zhijia.app.data.deviceprogram.DeviceProgramCloudProvisioner
import com.zhijia.app.data.deviceprogram.ble.BleDeviceProgramServer
import com.zhijia.app.data.deviceprogram.DeviceProgramSlotStore
import com.zhijia.app.data.deviceprogram.DeviceSimulationRepository
import com.zhijia.app.data.provision.FakeCommissioner
import com.zhijia.app.data.provision.LabDiscoverableFakeCommissioner
import com.zhijia.app.data.provision.LocalPresentation
import com.zhijia.app.data.provision.SimulatorPreferences
import com.zhijia.app.data.storage.PreferencesDeviceCacheStore
import com.zhijia.app.data.storage.PreferencesDevicePresentationStore
import com.zhijia.app.data.storage.PreferencesRoomStore
import com.zhijia.app.data.storage.HomeSceneStore
import com.zhijia.app.data.storage.PreferencesHomeSceneStore
import com.zhijia.app.data.storage.PreferencesUserCreatedRoomsStore
import com.zhijia.app.data.storage.UserCreatedRoomsStore
import com.zhijia.app.data.session.AndroidDeviceIdentity
import com.zhijia.app.data.session.AppPhase
import com.zhijia.app.data.session.AuthSession
import com.zhijia.app.data.session.EncryptedSessionStore
import com.zhijia.app.ui.UserMessages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class AppGraph(context: Context) {
    private val appContext = context.applicationContext
    val messages = UserMessages(appContext)
    val simulator = SimulatorPreferences(appContext)
    val appRolePreferences = AppRolePreferences(appContext)
    val bleDirectRepository = BleDirectRepository(appContext)
    val deviceProgramServer = BleDeviceProgramServer(appContext)
    private val _appRole = MutableStateFlow(appRolePreferences.currentRole())
    val appRole: StateFlow<AppRole> = _appRole.asStateFlow()
    val debugBackend = DebugBackendPreferences(appContext)
    val labBehaviorClient = LabBehaviorClient(apiBaseUrl = { debugBackend.apiBaseUrl() })
    val labDiscoverableStore = LabDiscoverableStore(debugBackend) { commissioning }
    val commissioner: FakeCommissioner
    val presentationStore = PreferencesDevicePresentationStore(appContext)
    val deviceCacheStore = PreferencesDeviceCacheStore(appContext)
    val roomStore = PreferencesRoomStore(appContext)
    val userCreatedRoomsStore: UserCreatedRoomsStore = PreferencesUserCreatedRoomsStore(appContext)
    val homeSceneStore: HomeSceneStore = PreferencesHomeSceneStore(appContext)
    val presentation = LocalPresentation(presentationStore)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val deviceProgramSlotStore = DeviceProgramSlotStore(appContext)
    val deviceSimulationRepository = DeviceSimulationRepository(deviceProgramServer, scope, deviceProgramSlotStore)
    val mqttHub = DeviceMqttStateHub(debugBackend, scope)
    val session: AuthSession
    private val backend: AppBackendHolder

    private val _backendGeneration = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val backendGeneration: SharedFlow<Unit> = _backendGeneration.asSharedFlow()

    val commissioning: CommissioningApi
        get() = backend.commissioning

    val usesLocalFakeCloud: Boolean
        get() = debugBackend.usesLocalFakeCloud()

    init {
        val device = AndroidDeviceIdentity(appContext)
        val store = EncryptedSessionStore(appContext)
        commissioner = LabDiscoverableFakeCommissioner(discoverableStore = labDiscoverableStore)
        backend = AppBackendHolder(debugBackend = debugBackend)
        session = AuthSession(
            store = store,
            apis = backend,
            device = device,
            text = messages::of,
        )
        backend.attachUnauthorizedNotifier(session)
    }

    fun start() {
        scope.launch { session.bootstrap() }
        scope.launch {
            session.phase
                .distinctUntilChanged { old, new ->
                    old.homeIdOrNull() == new.homeIdOrNull() &&
                        old.usesMqtt() == new.usesMqtt()
                }
                .collect { phase ->
                    syncMqttForPhase(phase)
                    val homeId = phase.homeIdOrNull()
                    if (homeId != null) {
                        presentation.switchHome(homeId)
                    } else if (phase is AppPhase.SignedOut) {
                        presentation.clearMemory()
                    }
                }
        }
    }

    /**
     * 设置里改宿主机 / 端口后立即生效，重建 Retrofit / MQTT。
     */
    fun applyDebugBackendChange() {
        backend.rebuild()
        labDiscoverableStore.invalidate()
        mqttHub.onBackendConfigChanged()
        scope.launch {
            syncMqttForPhase(session.phase.value)
            session.retryHomesAfterBackendChange()
            _backendGeneration.tryEmit(Unit)
        }
    }

    fun currentApiBaseUrl(): String = debugBackend.apiBaseUrl()

    fun enterDeviceProgramMode() {
        appRolePreferences.setRole(AppRole.DeviceProgram)
        _appRole.value = AppRole.DeviceProgram
    }

    fun exitDeviceProgramMode() {
        deviceSimulationRepository.slots.forEach { deviceSimulationRepository.clearSlotCloud(it.id) }
        deviceProgramServer.stop()
        deviceProgramServer.setCloudLinked(false)
        appRolePreferences.setRole(AppRole.Controller)
        _appRole.value = AppRole.Controller
    }

    fun deviceProgramCloudProvisioner(): DeviceProgramCloudProvisioner =
        DeviceProgramCloudProvisioner(
            appContext,
            commissioning,
            debugBackend,
            mqttHub,
            bleDirectRepository,
        )

    private fun syncMqttForPhase(phase: AppPhase) {
        if (phase.usesMqtt() && debugBackend.usesLocalFakeCloud()) {
            mqttHub.syncForPhase(phase.homeIdOrNull(), force = true)
        } else {
            mqttHub.disconnect()
        }
    }

    private fun AppPhase.homeIdOrNull(): String? = (this as? AppPhase.InHome)?.homeId

    private fun AppPhase.usesMqtt(): Boolean = this is AppPhase.InHome
}

val LocalAppGraph = staticCompositionLocalOf<AppGraph> {
    error("AppGraph 还没有放进界面")
}

class GraphFactory<T : ViewModel>(private val create: () -> T) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = create() as VM
}