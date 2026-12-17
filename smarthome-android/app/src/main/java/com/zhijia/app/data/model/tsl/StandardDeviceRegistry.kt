package com.zhijia.app.data.model.tsl

/**
 * 常见智能家居全套核心设备的标准物模型注册表。
 *
 * 覆盖业界家庭全屋智能核心 7 大品类：
 * 1. 智能门锁 (Lock)
 * 2. 智能调光灯 (Light)
 * 3. 温湿度环境传感器 (ClimateSensor)
 * 4. 智能变频空调 (AirConditioner)
 * 5. 智能窗帘电机 (Curtain)
 * 6. 智能计量插座 (SmartPlug)
 * 7. 人体存在/移动传感器 (MotionSensor)
 */
object StandardDeviceRegistry {

    /**
     * 1. 智能门锁物模型
     */
    val STANDARD_LOCK = ThingSpec(
        category = DeviceCategory.Lock,
        properties = listOf(
            PropertySpec(
                id = "locked",
                name = "门锁状态",
                type = DataType.Boolean,
                access = AccessMode.ReadOnly,
                description = "锁舌闭合状态（true 为已锁上，false 为已解锁）",
            ),
            PropertySpec(
                id = "battery",
                name = "剩余电量",
                type = DataType.Integer(min = 0, max = 100, step = 1),
                access = AccessMode.ReadOnly,
                unit = "%",
                description = "门锁电池电量百分比",
            ),
            PropertySpec(
                id = "door_open",
                name = "门磁状态",
                type = DataType.Boolean,
                access = AccessMode.ReadOnly,
                description = "门体开合传感器（true 为门开着，false 为门已关上）",
            ),
        ),
        actions = listOf(
            ActionSpec(id = "unlock", name = "远程开锁", isDangerous = true),
            ActionSpec(id = "lock", name = "一键反锁"),
        ),
    )

    /**
     * 2. 智能调光吸顶灯物模型
     */
    val STANDARD_LIGHT = ThingSpec(
        category = DeviceCategory.Light,
        properties = listOf(
            PropertySpec(
                id = "on",
                name = "电源开关",
                type = DataType.Boolean,
                access = AccessMode.ReadWrite,
                description = "灯光电源主开关",
            ),
            PropertySpec(
                id = "brightness",
                name = "亮度",
                type = DataType.Integer(min = 1, max = 100, step = 1),
                access = AccessMode.ReadWrite,
                unit = "%",
                description = "亮度百分比无极调节",
            ),
            PropertySpec(
                id = "color_temp",
                name = "色温",
                type = DataType.Integer(min = 2700, max = 6500, step = 100),
                access = AccessMode.ReadWrite,
                unit = "K",
                description = "暖光(2700K)到冷白光(6500K)无极调节",
            ),
        ),
        actions = listOf(
            ActionSpec(id = "toggle", name = "翻转开关"),
        ),
    )

    /**
     * 3. 温湿度环境传感器物模型
     */
    val STANDARD_CLIMATE_SENSOR = ThingSpec(
        category = DeviceCategory.ClimateSensor,
        properties = listOf(
            PropertySpec(
                id = "temperature",
                name = "当前室温",
                type = DataType.Float(min = -20f, max = 60f, step = 0.1f),
                access = AccessMode.ReadOnly,
                unit = "℃",
                description = "高精度数字温度读数",
            ),
            PropertySpec(
                id = "humidity",
                name = "相对湿度",
                type = DataType.Integer(min = 0, max = 100, step = 1),
                access = AccessMode.ReadOnly,
                unit = "%",
                description = "室内相对湿度读数",
            ),
            PropertySpec(
                id = "battery",
                name = "电池电量",
                type = DataType.Integer(min = 0, max = 100, step = 1),
                access = AccessMode.ReadOnly,
                unit = "%",
                description = "纽扣电池电量百分比",
            ),
        ),
    )

    /**
     * 智能风扇灯：风扇 + 可调光灯
     */
    val STANDARD_FAN_LIGHT = ThingSpec(
        category = DeviceCategory.FanLight,
        properties = listOf(
            PropertySpec(id = "fan_on", name = "风扇", type = DataType.Boolean, access = AccessMode.ReadWrite),
            PropertySpec(
                id = "speed",
                name = "风速",
                type = DataType.Integer(min = 0, max = 100, step = 1),
                access = AccessMode.ReadWrite,
                unit = "%",
            ),
            PropertySpec(id = "light_on", name = "灯开关", type = DataType.Boolean, access = AccessMode.ReadWrite),
            PropertySpec(
                id = "brightness",
                name = "灯光亮度",
                type = DataType.Integer(min = 1, max = 100, step = 1),
                access = AccessMode.ReadWrite,
                unit = "%",
            ),
            PropertySpec(
                id = "color_temp",
                name = "灯光色温",
                type = DataType.Integer(min = 2700, max = 6500, step = 100),
                access = AccessMode.ReadWrite,
                unit = "K",
            ),
        ),
    )

    /**
     * 4. 智能变频空调物模型
     */
    val STANDARD_AIR_CONDITIONER = ThingSpec(
        category = DeviceCategory.AirConditioner,
        properties = listOf(
            PropertySpec(
                id = "power",
                name = "空调开关",
                type = DataType.Boolean,
                access = AccessMode.ReadWrite,
            ),
            PropertySpec(
                id = "target_temp",
                name = "设定温度",
                type = DataType.Integer(min = 16, max = 30, step = 1),
                access = AccessMode.ReadWrite,
                unit = "℃",
            ),
            PropertySpec(
                id = "current_temperature",
                name = "室内当前温度",
                type = DataType.Float(min = -10f, max = 50f, step = 0.1f),
                access = AccessMode.ReadOnly,
                unit = "℃",
            ),
            PropertySpec(
                id = "mode",
                name = "运行模式",
                type = DataType.Enum(
                    options = listOf(
                        EnumOption("cool", "制冷"),
                        EnumOption("heat", "制热"),
                        EnumOption("fan", "送风"),
                        EnumOption("dry", "除湿"),
                        EnumOption("auto", "自动"),
                    ),
                ),
                access = AccessMode.ReadWrite,
            ),
            PropertySpec(
                id = "fan_speed",
                name = "送风档位",
                type = DataType.Enum(
                    options = listOf(
                        EnumOption("auto", "自动风"),
                        EnumOption("low", "低速"),
                        EnumOption("medium", "中速"),
                        EnumOption("high", "高速"),
                    ),
                ),
                access = AccessMode.ReadWrite,
            ),
        ),
    )

    /**
     * 5. 智能窗帘电机物模型
     */
    val STANDARD_CURTAIN = ThingSpec(
        category = DeviceCategory.Curtain,
        properties = listOf(
            PropertySpec(
                id = "position",
                name = "开合行程",
                type = DataType.Integer(min = 0, max = 100, step = 1),
                access = AccessMode.ReadWrite,
                unit = "%",
                description = "0% 为全关，100% 为全开",
            ),
            PropertySpec(
                id = "state",
                name = "电机状态",
                type = DataType.Enum(
                    options = listOf(
                        EnumOption("stopped", "已停止"),
                        EnumOption("opening", "正在开帘"),
                        EnumOption("closing", "正在关帘"),
                    ),
                ),
                access = AccessMode.ReadOnly,
            ),
        ),
        actions = listOf(
            ActionSpec(id = "open", name = "一键全开"),
            ActionSpec(id = "close", name = "一键全关"),
            ActionSpec(id = "stop", name = "暂停运行"),
        ),
    )

    /**
     * 6. 智能计量插座物模型
     */
    val STANDARD_SMART_PLUG = ThingSpec(
        category = DeviceCategory.SmartPlug,
        properties = listOf(
            PropertySpec(
                id = "power",
                name = "通电控制",
                type = DataType.Boolean,
                access = AccessMode.ReadWrite,
            ),
            PropertySpec(
                id = "current_power_w",
                name = "实时功率",
                type = DataType.Float(min = 0f, max = 3500f, step = 0.1f),
                access = AccessMode.ReadOnly,
                unit = "W",
            ),
            PropertySpec(
                id = "voltage_v",
                name = "当前电压",
                type = DataType.Float(min = 0f, max = 250f, step = 0.1f),
                access = AccessMode.ReadOnly,
                unit = "V",
            ),
            PropertySpec(
                id = "total_energy_kwh",
                name = "累计用电量",
                type = DataType.Float(min = 0f, max = 9999f, step = 0.01f),
                access = AccessMode.ReadOnly,
                unit = "kWh",
            ),
        ),
    )

    /**
     * 7. 人体存在 / 移动传感器物模型
     */
    val STANDARD_MOTION_SENSOR = ThingSpec(
        category = DeviceCategory.MotionSensor,
        properties = listOf(
            PropertySpec(
                id = "presence",
                name = "人体活动",
                type = DataType.Boolean,
                access = AccessMode.ReadOnly,
                description = "true 为感应到有人移动/存在，false 为无人",
            ),
            PropertySpec(
                id = "illuminance_lux",
                name = "环境光照",
                type = DataType.Integer(min = 0, max = 10000, step = 1),
                access = AccessMode.ReadOnly,
                unit = "lx",
            ),
            PropertySpec(
                id = "battery",
                name = "电池电量",
                type = DataType.Integer(min = 0, max = 100, step = 1),
                access = AccessMode.ReadOnly,
                unit = "%",
            ),
        ),
    )

    /**
     * 根据设备标识（ID、Model、能力字段、实时字段）自动解析对应的物模型规范。
     *
     * 具备“自适应动态补全（Dynamic Auto-Inference）”机制：
     * 若硬件上报了标准规范之外的自定义字段，会自动作为只读/读写属性补入面板，保证 0 丢失。
     */
    fun resolveThingSpec(
        deviceId: String,
        model: String? = null,
        capabilities: Map<String, Any?>? = null,
        liveFields: Map<String, Any?>? = null,
    ): ThingSpec {
        val id = deviceId.lowercase()
        val m = model?.lowercase().orEmpty()
        val allKeys = mutableSetOf<String>().apply {
            capabilities?.keys?.let { addAll(it) }
            liveFields?.keys?.let { addAll(it) }
        }

        val baseSpec = when {
            id.startsWith("lock") || m.contains("lock") || allKeys.contains("locked") || allKeys.contains("lock_state") ->
                STANDARD_LOCK

            allKeys.contains("fan_on") || m.contains("fan_light") || m.contains("fanlight") ->
                STANDARD_FAN_LIGHT

            allKeys.contains("target_temp") || allKeys.contains("target_temperature") ||
                m.contains("zh-ac") || (id.startsWith("dp-") && m.contains("ac")) ->
                STANDARD_AIR_CONDITIONER

            id.startsWith("light") || (m.contains("light") && !m.contains("fan")) ||
                (allKeys.contains("brightness") && !allKeys.contains("fan_on")) ||
                (allKeys.contains("color_temp") && !allKeys.contains("fan_on")) ->
                STANDARD_LIGHT

            id.startsWith("sensor") || id.startsWith("temp") || m.contains("sensor") || allKeys.contains("temperature") || allKeys.contains("humidity") ->
                STANDARD_CLIMATE_SENSOR

            id.startsWith("ac") || id.startsWith("air") || m.contains("aircon") ->
                STANDARD_AIR_CONDITIONER

            id.startsWith("curtain") || m.contains("curtain") || allKeys.contains("position") ->
                STANDARD_CURTAIN

            id.startsWith("plug") || id.startsWith("socket") || m.contains("plug") || allKeys.contains("current_power_w") || allKeys.contains("power_w") ->
                STANDARD_SMART_PLUG

            id.startsWith("motion") || id.startsWith("pir") || m.contains("motion") || allKeys.contains("presence") ->
                STANDARD_MOTION_SENSOR

            allKeys.contains("power") && !allKeys.contains("on") ->
                STANDARD_AIR_CONDITIONER

            allKeys.contains("on") ->
                STANDARD_LIGHT

            else -> ThingSpec(category = DeviceCategory.Generic, properties = emptyList())
        }

        // 检查是否有未在标准 spec 中声明的额外字段，动态补全为自适应属性
        val declaredIds = baseSpec.properties.map { it.id }.toSet()
        val extraProps = mutableListOf<PropertySpec>()
        for ((key, value) in (liveFields ?: emptyMap())) {
            if (key in declaredIds || key in IGNORED_META_KEYS) continue
            val inferredType = when (value) {
                is Boolean -> DataType.Boolean
                is Number -> DataType.Float()
                else -> DataType.String
            }
            extraProps.add(
                PropertySpec(
                    id = key,
                    name = key,
                    type = inferredType,
                    access = AccessMode.ReadOnly,
                ),
            )
        }

        return if (extraProps.isEmpty()) {
            baseSpec
        } else {
            baseSpec.copy(properties = baseSpec.properties + extraProps)
        }
    }

    private val IGNORED_META_KEYS = setOf("id", "deviceId", "homeId", "ts", "online", "name", "deviceType")
}

