package com.zhijia.app.data.provision

enum class DeviceLifecycleEvent(val wire: String) {
    CommissioningStarted("commissioning_started"),
    Commissioned("commissioned"),
    ClaimDenied("claim_denied"),
    Removed("removed"),
}

data class LifecycleEnvelope(
    val eventId: String,
    val homeId: String,
    val domain: String = "device",
    val type: String,
    val ts: String,
    val sourceDeviceId: String? = null,
    val actor: String? = null,
    val severity: String = "info",
    val payload: Map<String, Any?> = emptyMap(),
)

class FakeEventBus {
    private val items = mutableListOf<LifecycleEnvelope>()

    fun emit(event: LifecycleEnvelope) {
        items += event
    }

    fun snapshot(): List<LifecycleEnvelope> = items.toList()

    fun ofType(type: DeviceLifecycleEvent): List<LifecycleEnvelope> =
        items.filter { it.type == type.wire }
}
