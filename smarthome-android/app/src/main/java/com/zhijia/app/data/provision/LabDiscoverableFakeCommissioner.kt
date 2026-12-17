package com.zhijia.app.data.provision

import com.zhijia.app.data.lab.LabDiscoverableEntry
import com.zhijia.app.data.lab.LabDiscoverableStore
import com.zhijia.app.data.lab.DebugBackendPreferences

/**
 * App 接实验室：发现列表与 serial_hint 来自 lab 可发现替身仓；Mock 内建仍走 [InMemoryFakeCommissioner]。
 */
class LabDiscoverableFakeCommissioner(
    private val debugBackend: DebugBackendPreferences,
    private val discoverableStore: LabDiscoverableStore,
    private val mockCommissioner: InMemoryFakeCommissioner,
) : FakeCommissioner {
    override val channels: Set<CommissionChannel> = mockCommissioner.channels
    override val wifiVault: WifiVault = mockCommissioner.wifiVault

    override fun discover(channel: CommissionChannel): List<MockDevice> {
        if (!debugBackend.usesLocalFakeCloud()) {
            return mockCommissioner.discover(channel)
        }
        return discoverableStore.entriesFor(channel).map { it.toMockDevice() }
    }

    override fun run(request: LocalRunRequest): LocalRunResult {
        if (!debugBackend.usesLocalFakeCloud()) {
            return mockCommissioner.run(request)
        }
        return runLabLocal(request)
    }

    private fun runLabLocal(request: LocalRunRequest): LocalRunResult {
        if (request.outcome != LocalOutcome.Success) {
            return LocalRunResult(outcome = request.outcome)
        }
        if (request.channel == CommissionChannel.Matter &&
            request.hint == InMemoryFakeCommissioner.INVALID_CODE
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
}
