package com.zhijia.app.data.model.tsl

/**
 * 智能家居统一物模型（Thing Specification Language - TSL）核心契约定义。
 *
 * 物模型是物理设备在数字世界的标准化抽象，将一切智能硬件拆解为三大维度：
 * 1. 属性（Property）：设备的实时可感知状态（如开关、温度、亮度、电量）
 * 2. 行为 / 动作（Action）：设备的一次性命令调用（如开锁、校准行程）
 * 3. 事件（Event）：设备主动上报的重要通知（如门未关告警、开门审计记录）
 */

/**
 * 属性数据类型规范
 */
sealed interface DataType {
    /** 布尔型：适用于开关状态、在线离线、有人/无人等二值属性 */
    data object Boolean : DataType

    /** 整数型：适用于档位、整数百分比、步长整数调节 */
    data class Integer(
        val min: Int? = null,
        val max: Int? = null,
        val step: Int = 1,
    ) : DataType

    /** 浮点型：适用于高精度读数（如温湿度、电压、功率） */
    data class Float(
        val min: kotlin.Float? = null,
        val max: kotlin.Float? = null,
        val step: kotlin.Float = 0.1f,
    ) : DataType

    /** 枚举型：适用于模式切换（如制冷/制热、风速低/中/高） */
    data class Enum(
        val options: List<EnumOption>,
    ) : DataType

    /** 字符串型：文本描述、版本号等 */
    data object String : DataType
}

/**
 * 枚举项选项
 */
data class EnumOption(
    val value: String,
    val label: String,
)

/**
 * 属性访问模式
 */
enum class AccessMode {
    /** 只读属性：App 仅展示，不允许下发修改（如环境温度、电量、传感器触发） */
    ReadOnly,

    /** 可读写属性：App 既可实时展示，也能下发控制指令（如灯光亮度、目标温度、开关） */
    ReadWrite,
}

/**
 * 单个属性规范（Property Spec）
 */
data class PropertySpec(
    val id: String,
    val name: String,
    val type: DataType,
    val access: AccessMode,
    val unit: String? = null,
    val description: String? = null,
)

/**
 * 设备行为 / 动作规范（Action Spec）
 */
data class ActionSpec(
    val id: String,
    val name: String,
    val description: String? = null,
    val isDangerous: Boolean = false,
)

/**
 * 设备类别枚举
 */
enum class DeviceCategory(val displayName: String) {
    Lock("智能门锁"),
    Light("智能调光灯"),
    FanLight("智能风扇灯"),
    ClimateSensor("温湿度传感器"),
    AirConditioner("智能空调"),
    Curtain("智能窗帘"),
    SmartPlug("计量插座"),
    MotionSensor("人体存在传感器"),
    Generic("通用智能设备"),
}

/**
 * 完整的单品类物模型规范（Thing Spec）
 */
data class ThingSpec(
    val category: DeviceCategory,
    val properties: List<PropertySpec>,
    val actions: List<ActionSpec> = emptyList(),
)

