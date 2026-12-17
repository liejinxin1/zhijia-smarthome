package com.zhijia.app.data.provision

/**
 * 与真机配网同一套本地接口。W2 的实现是内存模拟，不连热点、不把 Wi-Fi 明文送出进程。
 */
interface FakeCommissioner {
    val channels: Set<CommissionChannel>
    val wifiVault: WifiVault

    fun discover(channel: CommissionChannel): List<MockDevice>

    fun run(request: LocalRunRequest): LocalRunResult
}

enum class CommissionChannel(val wire: String) {
    Matter("matter"),
    Ble("ble"),
    SoftAp("softap"),
    ;

    companion object {
        fun fromWire(value: String): CommissionChannel? = entries.find { it.wire == value }
    }
}

enum class LocalOutcome {
    Success,
    Timeout,
    Cancel,
    ClaimDenied,
    InvalidCode,
}

data class LocalRunRequest(
    val channel: CommissionChannel,
    val outcome: LocalOutcome,
    val hint: String? = null,
    val deviceId: String? = null,
    val clientSessionId: String? = null,
)

/**
 * 只留在本地。禁止放进云请求、日志或 commissioned body。
 */
data class LocalRunResult(
    val outcome: LocalOutcome,
    val clientDeviceTempId: String? = null,
    val publicKey: String? = null,
    val nodeIds: List<String>? = null,
    val model: String? = null,
    val manufacturer: String? = null,
    val serialHint: String? = null,
    val capabilitiesHint: Map<String, Any?>? = null,
    val cloudDependent: Boolean = false,
    val suggestGateway: Boolean = false,
)

class WifiVault {
    private val credentials = linkedMapOf<String, Pair<String, String>>()

    fun save(clientSessionId: String, ssid: String, password: String) {
        credentials[clientSessionId] = ssid to password
    }

    fun contains(clientSessionId: String): Boolean = credentials.containsKey(clientSessionId)

    fun size(): Int = credentials.size
}

data class MockDevice(
    val id: String,
    val name: String,
    val channel: CommissionChannel,
    val matterCode: String? = null,
    val model: String,
    val manufacturer: String,
    val ownedByOtherHome: Boolean = false,
    val cloudDependent: Boolean = false,
    val suggestGateway: Boolean = false,
    /** BLE 发现列表携带的设备程序类型 wire，避免仅依赖展示名推断 */
    val deviceProgramTypeWire: String? = null,
)

class DeviceCatalog {
    val devices: List<MockDevice> = listOf(
        MockDevice(
            id = "matter-lock",
            name = "客厅门锁",
            channel = CommissionChannel.Matter,
            matterCode = "34970112332",
            model = "Zhijia Lock",
            manufacturer = "Zhijia",
            suggestGateway = true,
        ),
        MockDevice(
            id = "matter-owned",
            name = "已属他人门锁",
            channel = CommissionChannel.Matter,
            matterCode = "11111111111",
            model = "Zhijia Lock",
            manufacturer = "Zhijia",
            ownedByOtherHome = true,
            suggestGateway = true,
        ),
        MockDevice(
            id = "matter-cloud",
            name = "云端门锁",
            channel = CommissionChannel.Matter,
            matterCode = "22222222222",
            model = "Cloud Lock",
            manufacturer = "Zhijia",
            cloudDependent = true,
            suggestGateway = false,
        ),
        MockDevice(
            id = "ble-bulb",
            name = "卧室灯泡",
            channel = CommissionChannel.Ble,
            model = "Zhijia Bulb",
            manufacturer = "Zhijia",
        ),
        MockDevice(
            id = "ble-owned",
            name = "别人的传感器",
            channel = CommissionChannel.Ble,
            model = "Zhijia Sensor",
            manufacturer = "Zhijia",
            ownedByOtherHome = true,
        ),
        MockDevice(
            id = "softap-gateway",
            name = "玄关网关",
            channel = CommissionChannel.SoftAp,
            model = "Zhijia Gateway",
            manufacturer = "Zhijia",
        ),
    )

    fun find(id: String?): MockDevice? = devices.find { it.id == id }

    fun owned(serialHint: String?, tempId: String?): Boolean {
        if (serialHint == OWNED_SERIAL || tempId == OWNED_SERIAL) return true
        return devices.any { device ->
            device.ownedByOtherHome && (device.id == serialHint || device.id == tempId || device.matterCode == serialHint)
        }
    }

    companion object {
        const val OWNED_SERIAL = "owned-other"
        const val OTHER_HOME = "other-home"
    }
}

class InMemoryFakeCommissioner(
    private val catalog: DeviceCatalog = DeviceCatalog(),
    override val wifiVault: WifiVault = WifiVault(),
) : FakeCommissioner {
    override val channels: Set<CommissionChannel> = CommissionChannel.entries.toSet()

    override fun discover(channel: CommissionChannel): List<MockDevice> =
        catalog.devices.filter { it.channel == channel }

    override fun run(request: LocalRunRequest): LocalRunResult {
        val selected = catalog.find(request.deviceId)
            ?: catalog.devices.find { it.channel == request.channel && it.matterCode != null && it.matterCode == request.hint }
            ?: catalog.devices.firstOrNull { it.channel == request.channel && !it.ownedByOtherHome && !it.cloudDependent }
        val outcome = when {
            request.outcome != LocalOutcome.Success -> request.outcome
            request.channel == CommissionChannel.Matter && request.hint == INVALID_CODE -> LocalOutcome.InvalidCode
            selected?.ownedByOtherHome == true -> LocalOutcome.ClaimDenied
            else -> LocalOutcome.Success
        }
        if (outcome != LocalOutcome.Success && outcome != LocalOutcome.ClaimDenied) {
            return LocalRunResult(outcome = outcome)
        }
        val device = selected
        val serial = when {
            outcome != LocalOutcome.ClaimDenied -> device?.matterCode ?: device?.id
            device?.ownedByOtherHome == true -> device.matterCode ?: device.id
            else -> DeviceCatalog.OWNED_SERIAL
        }
        return LocalRunResult(
            outcome = outcome,
            clientDeviceTempId = device?.id ?: "temp-${request.channel.wire}",
            publicKey = "pk-${device?.id ?: request.channel.wire}",
            nodeIds = if (request.channel == CommissionChannel.Matter) listOf("node-${device?.id ?: "1"}") else null,
            model = device?.model,
            manufacturer = device?.manufacturer,
            serialHint = serial,
            capabilitiesHint = mapOf("lock_state" to true),
            cloudDependent = device?.cloudDependent == true,
            suggestGateway = device?.suggestGateway == true && device?.cloudDependent != true,
        )
    }

    companion object {
        const val INVALID_CODE = "00000000000"
    }
}
