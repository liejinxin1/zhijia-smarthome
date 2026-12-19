package com.zhijia.app.data.provision

import com.zhijia.app.data.lab.LabDiscoverableEntry
import com.zhijia.app.data.lab.LabDiscoverableStore

/**
 * App 接实验室：发现列表与 serial_hint 来自云端可发现设备仓。
 */
class LabDiscoverableFakeCommissioner(
    private val discoverableStore: LabDiscoverableStore,
    override val wifiVault: WifiVault = WifiVault(),
) : FakeCommissioner {
    override val channels: Set<CommissionChannel> = CommissionChannel.entries.toSet()

    override fun discover(channel: CommissionChannel): List<MockDevice> =
        discoverableStore.entriesFor(channel).map { it.toMockDevice() }

    override fun run(request: LocalRunRequest): LocalRunResult {
        if (request.outcome != LocalOutcome.Success) {
            return LocalRunResult(outcome = request.outcome)
        }
        if (request.channel == CommissionChannel.Matter &&
            request.hint == INVALID_MATTER_CODE
        ) {
            return LocalRunResult(outcome = LocalOutcome.InvalidCode)
        }
        val entry = resolveLabEntry(request)
            ?: return LocalRunResult(outcome = LocalOutcome.Timeout)
        return buildLabSuccess(request, entry)
    }

    private fun resolveLabEntry(request: LocalRunRequest): LabDiscoverableEntry? {
        discoverableStore.findById(request.deviceId)?.let { return it }
        if (!request.deviceId.isNullOrBlank()) return null
        return discoverableStore.findByMatterHint(request.hint, request.channel)
    }

    private fun buildLabSuccess(request: LocalRunRequest, entry: LabDiscoverableEntry): LocalRunResult {
        val capabilities = entry.capabilities.ifEmpty {
            defaultCapabilities(entry)
        }
        return LocalRunResult(
            outcome = LocalOutcome.Success,
            clientDeviceTempId = entry.deviceId,
            publicKey = "pk-${entry.deviceId}",
            nodeIds = if (request.channel == CommissionChannel.Matter) {
                listOf("node-${entry.deviceId}")
            } else {
                null
            },
            model = entry.model,
            manufacturer = entry.manufacturer,
            serialHint = entry.deviceId,
            capabilitiesHint = capabilities,
            cloudDependent = false,
            suggestGateway = entry.suggestGateway,
        )
    }

    private fun defaultCapabilities(entry: LabDiscoverableEntry): Map<String, Any?> {
        val type = entry.deviceType.lowercase()
        val id = entry.deviceId.lowercase()
        return when {
            type.contains("lock") || id.startsWith("lock-") -> mapOf("lock_state" to true)
            type.contains("light") || id.startsWith("light-") -> mapOf("on" to true, "brightness" to true)
            type.contains("ac") || id.startsWith("ac-") -> mapOf("power" to true, "target_temp" to true)
            type.contains("curtain") || id.startsWith("curtain-") -> mapOf("position" to true)
            else -> emptyMap()
        }
    }

    companion object {
        /** Matter 无效配对码，用于本地校验分支（与历史内建 Mock 约定一致）。 */
        const val INVALID_MATTER_CODE = "00000000000"
    }
}