package com.zhijia.app.data.deviceprogram

/**
 * 发现列表展示名：有制造商数据解析出的类型时，以类型为准，不信任系统蓝牙名里的旧类型字样。
 */
object BleDirectDisplayNames {
    fun forResolvedType(
        resolvedType: DeviceProgramType,
        typeFromManufacturer: Boolean,
        bluetoothName: String,
    ): String {
        val canonical = ZhijiaBleProtocol.uiListDisplayName(resolvedType)
        if (typeFromManufacturer) return canonical
        val name = bluetoothName.trim()
        if (name.isEmpty()) return canonical
        if (name.startsWith(ZhijiaBleProtocol.ADVERTISE_NAME_PREFIX) &&
            name.contains(resolvedType.displayName)
        ) {
            return name
        }
        // 空口短名（如「智能门锁」）也映射为带品牌前缀的列表展示名
        if (name == resolvedType.displayName || name.startsWith("${resolvedType.displayName}-")) {
            return canonical
        }
        return canonical
    }
}