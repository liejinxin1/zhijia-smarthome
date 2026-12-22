package com.zhijia.app.ui.home

import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.model.tsl.DeviceCategory
import com.zhijia.app.data.model.tsl.StandardDeviceRegistry
import com.zhijia.app.data.model.tsl.ThingSpec

/**
 * 场景执行时，为单台设备生成与控制页一致的 MQTT 载荷。
 * 与控制页 [com.zhijia.app.ui.commission.DeviceDetailViewModel.setProperty] /
 * [com.zhijia.app.ui.commission.DeviceDetailViewModel.triggerAction] 对齐，不单独发明协议。
 */
sealed class SceneCommandPlan {
    data class Command(val payload: Map<String, Any?>) : SceneCommandPlan()
    /** 无法执行的说明，会进入失败提示列表 */
    data class Unsupported(val reason: String) : SceneCommandPlan()
}

object SceneExecutionPlanner {
    fun plan(
        device: CloudDevice,
        wantPowerOn: Boolean,
        liveFields: Map<String, Any?>,
        displayName: String,
    ): SceneCommandPlan {
        val spec = StandardDeviceRegistry.resolveThingSpec(
            deviceId = device.id,
            model = device.model,
            capabilities = null,
            liveFields = liveFields,
        )
        return when (spec.category) {
            DeviceCategory.Lock -> planLock(wantPowerOn, displayName)
            DeviceCategory.Curtain -> planCurtain(wantPowerOn, spec, displayName)
            DeviceCategory.AirConditioner -> planPowerSwitch(wantPowerOn)
            DeviceCategory.SmartPlug -> planPowerSwitch(wantPowerOn)
            DeviceCategory.Light,
            DeviceCategory.FanLight,
            -> planLightSwitch(wantPowerOn)
            DeviceCategory.MotionSensor,
            DeviceCategory.ClimateSensor,
            -> SceneCommandPlan.Unsupported(displayName)
            DeviceCategory.Generic -> planGeneric(wantPowerOn, spec, liveFields, displayName)
        }
    }

    /** 门锁：场景只允许上锁，不允许远程开锁。 */
    private fun planLock(wantPowerOn: Boolean, displayName: String): SceneCommandPlan {
        if (wantPowerOn) {
            return SceneCommandPlan.Unsupported("$displayName（场景不会远程开锁）")
        }
        return SceneCommandPlan.Command(mapOf("action" to "lock"))
    }

    /** 窗帘：与控制页动作按钮一致，开帘 open / 关帘 close。 */
    private fun planCurtain(
        wantPowerOn: Boolean,
        spec: ThingSpec,
        displayName: String,
    ): SceneCommandPlan {
        val actionId = if (wantPowerOn) "open" else "close"
        if (spec.actions.none { it.id == actionId }) {
            return SceneCommandPlan.Unsupported(displayName)
        }
        return SceneCommandPlan.Command(mapOf("action" to actionId))
    }

    /** 灯类：与控制页 setLight 相同，仅 action on/off。 */
    private fun planLightSwitch(wantPowerOn: Boolean): SceneCommandPlan {
        val action = if (wantPowerOn) "on" else "off"
        return SceneCommandPlan.Command(mapOf("action" to action))
    }

    /** 空调、插座：与控制页 power 开关相同。 */
    private fun planPowerSwitch(wantPowerOn: Boolean): SceneCommandPlan {
        return if (wantPowerOn) {
            SceneCommandPlan.Command(mapOf("action" to "on", "power" to true))
        } else {
            SceneCommandPlan.Command(mapOf("action" to "off", "power" to false))
        }
    }

    /** 未归入标准品类的设备：仅在存在可写 on 或 power 时尝试开关。 */
    private fun planGeneric(
        wantPowerOn: Boolean,
        spec: ThingSpec,
        liveFields: Map<String, Any?>,
        displayName: String,
    ): SceneCommandPlan {
        val propIds = spec.properties.map { it.id }.toSet()
        val hasOn = "on" in propIds || "on" in liveFields
        val hasPower = "power" in propIds || "power" in liveFields
        return when {
            hasOn -> planLightSwitch(wantPowerOn)
            hasPower -> planPowerSwitch(wantPowerOn)
            else -> SceneCommandPlan.Unsupported(displayName)
        }
    }
}