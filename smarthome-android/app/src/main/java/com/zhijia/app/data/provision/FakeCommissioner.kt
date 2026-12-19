package com.zhijia.app.data.provision

/**
 * 与真机配网同一套本地接口。实验室实现从云端可发现列表取材，不把 Wi-Fi 明文送出进程。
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

