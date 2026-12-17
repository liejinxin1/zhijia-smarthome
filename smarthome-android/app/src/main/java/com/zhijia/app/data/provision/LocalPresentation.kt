package com.zhijia.app.data.provision

import com.zhijia.app.data.storage.DevicePresentationStore
import com.zhijia.app.data.storage.PersistedPresentation

/**
 * 名称、房间和影子样例保存在本机持久化存储中，并按家庭（homeId）进行上下文隔离，
 * 杜绝多用户或多家庭间的数据串扰。
 */
class LocalPresentation(
    private val store: DevicePresentationStore? = null,
) {
    var activeHomeId: String = "default"
        private set

    private val names = mutableMapOf<String, String>()
    private val rooms = mutableMapOf<String, String>()
    private val shadows = mutableMapOf<String, Map<String, Any?>>()
    private val cloudDependentFlags = mutableMapOf<String, Boolean>()
    private val suggestGatewayFlags = mutableMapOf<String, Boolean>()

    init {
        loadForHome(activeHomeId)
    }

    /**
     * 切换当前活跃家庭，从持久化中加载该家庭下的设备展示，实现多家庭与多账号隔离。
     */
    fun switchHome(homeId: String?) {
        val target = homeId?.ifBlank { "default" } ?: "default"
        if (target == activeHomeId && names.isNotEmpty()) return
        activeHomeId = target
        loadForHome(target)
    }

    /**
     * 用户登出或会话过期被踢下线时，清空内存映射，防止下一位登录用户读取到上任用户数据。
     */
    fun clearMemory() {
        names.clear()
        rooms.clear()
        shadows.clear()
        cloudDependentFlags.clear()
        suggestGatewayFlags.clear()
        activeHomeId = "default"
    }

    /**
     * 删除家庭时清空该家庭在持久化磁盘上的全部配置。
     */
    fun clearHome(homeId: String) {
        val target = homeId.ifBlank { "default" }
        store?.clear(target)
        if (activeHomeId == target) {
            clearMemory()
        }
    }

    private fun loadForHome(homeId: String) {
        names.clear()
        rooms.clear()
        shadows.clear()
        cloudDependentFlags.clear()
        suggestGatewayFlags.clear()
        store?.loadAll(homeId)?.forEach { (deviceId, p) ->
            p.name?.let { names[deviceId] = it }
            p.room?.let { rooms[deviceId] = it }
            p.shadow?.let { shadows[deviceId] = it }
            p.cloudDependent?.let { cloudDependentFlags[deviceId] = it }
            p.suggestGateway?.let { suggestGatewayFlags[deviceId] = it }
        }
    }

    fun save(deviceId: String, name: String, room: String, homeId: String = activeHomeId) {
        if (homeId != activeHomeId) {
            switchHome(homeId)
        }
        val trimmedName = name.trim().ifBlank { null }
        val trimmedRoom = room.trim().ifBlank { null }
        if (trimmedName != null) names[deviceId] = trimmedName
        if (trimmedRoom != null) rooms[deviceId] = trimmedRoom
        persist(homeId, deviceId)
    }

    fun name(deviceId: String): String? = names[deviceId]

    fun room(deviceId: String): String? = rooms[deviceId]

    fun rememberShadow(deviceId: String, capabilities: Map<String, Any?>, homeId: String = activeHomeId) {
        if (homeId != activeHomeId) switchHome(homeId)
        shadows[deviceId] = capabilities
        persist(homeId, deviceId)
    }

    fun saveCommissionHints(
        deviceId: String,
        cloudDependent: Boolean,
        suggestGateway: Boolean,
        homeId: String = activeHomeId,
    ) {
        if (homeId != activeHomeId) switchHome(homeId)
        cloudDependentFlags[deviceId] = cloudDependent
        suggestGatewayFlags[deviceId] = suggestGateway && !cloudDependent
        persist(homeId, deviceId)
    }

    fun remove(deviceId: String, homeId: String = activeHomeId) {
        names.remove(deviceId)
        rooms.remove(deviceId)
        shadows.remove(deviceId)
        cloudDependentFlags.remove(deviceId)
        suggestGatewayFlags.remove(deviceId)
        store?.remove(homeId, deviceId)
    }

    fun suggestGateway(deviceId: String): Boolean = suggestGatewayFlags[deviceId] == true

    fun cloudDependentOverride(deviceId: String): Boolean? = cloudDependentFlags[deviceId]

    fun shadow(deviceId: String): Map<String, Any?>? = shadows[deviceId]

    private fun persist(homeId: String, deviceId: String) {
        store?.save(
            homeId,
            deviceId,
            PersistedPresentation(
                name = names[deviceId],
                room = rooms[deviceId],
                shadow = shadows[deviceId],
                cloudDependent = cloudDependentFlags[deviceId],
                suggestGateway = suggestGatewayFlags[deviceId],
            ),
        )
    }
}
