package com.zhijia.app.ui.deviceprogram

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zhijia.app.data.deviceprogram.DeviceControlCommand
import com.zhijia.app.data.deviceprogram.DeviceProgramState
import com.zhijia.app.data.deviceprogram.DeviceProgramType
import com.zhijia.app.ui.theme.ZhijiaButton
import com.zhijia.app.ui.theme.ZhijiaOutlinedButton

@Composable
fun DeviceProgramSlotControls(
    slotId: String,
    type: DeviceProgramType,
    state: DeviceProgramState?,
    enabled: Boolean,
    mqttOnline: Boolean,
    onCommand: (DeviceControlCommand) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (type) {
            DeviceProgramType.Light -> {
                val s = state as? DeviceProgramState.Light
                LightPowerRow(s?.on == true, enabled, onCommand)
                BrightnessColorTempSliders(
                    enabled = enabled && mqttOnline,
                    brightness = (s?.brightness ?: 70).toFloat(),
                    colorTemp = (s?.colorTemp ?: 4000).toFloat(),
                    stateKey = "${slotId}_${s?.brightness}_${s?.colorTemp}",
                    onCommand = onCommand,
                )
            }
            DeviceProgramType.Lock -> {
                val locked = (state as? DeviceProgramState.Lock)?.locked != false
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZhijiaButton(onClick = { onCommand(DeviceControlCommand.SetLocked(false)) }, enabled = enabled) {
                        Text("解锁")
                    }
                    ZhijiaOutlinedButton(onClick = { onCommand(DeviceControlCommand.SetLocked(true)) }, enabled = enabled) {
                        Text("上锁")
                    }
                }
                Text("状态：${if (locked) "已上锁" else "已解锁"}", style = MaterialTheme.typography.bodySmall)
            }
            DeviceProgramType.FanLight -> {
                val s = state as? DeviceProgramState.FanLight
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZhijiaButton(onClick = { onCommand(DeviceControlCommand.SetFan(true, s?.speed ?: 30)) }, enabled = enabled) {
                        Text("开风扇")
                    }
                    ZhijiaOutlinedButton(onClick = { onCommand(DeviceControlCommand.SetFan(false)) }, enabled = enabled) {
                        Text("关风扇")
                    }
                }
                var speed by remember(slotId, s?.speed) { mutableFloatStateOf((s?.speed ?: 30).toFloat()) }
                Text("风速 ${speed.toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = speed,
                    onValueChange = { speed = it },
                    onValueChangeFinished = { onCommand(DeviceControlCommand.SetFanSpeed(speed.toInt())) },
                    valueRange = 0f..100f,
                    enabled = enabled && mqttOnline,
                    modifier = Modifier.fillMaxWidth(),
                )
                LightPowerRow(s?.lightOn == true, enabled, onCommand)
                BrightnessColorTempSliders(
                    enabled = enabled && mqttOnline,
                    brightness = (s?.brightness ?: 70).toFloat(),
                    colorTemp = (s?.colorTemp ?: 4000).toFloat(),
                    stateKey = "${slotId}_${s?.brightness}_${s?.colorTemp}",
                    onCommand = onCommand,
                )
            }
            DeviceProgramType.AirConditioner -> {
                val s = state as? DeviceProgramState.AirConditioner
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ZhijiaButton(onClick = { onCommand(DeviceControlCommand.SetAcPower(true)) }, enabled = enabled) {
                        Text("开空调")
                    }
                    ZhijiaOutlinedButton(onClick = { onCommand(DeviceControlCommand.SetAcPower(false)) }, enabled = enabled) {
                        Text("关空调")
                    }
                }
                var temp by remember(slotId, s?.targetTemp) { mutableFloatStateOf((s?.targetTemp ?: 26).toFloat()) }
                Text("设定温度 ${temp.toInt()}°C", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = temp,
                    onValueChange = { temp = it },
                    onValueChangeFinished = { onCommand(DeviceControlCommand.SetTargetTemp(temp.toInt())) },
                    valueRange = 16f..30f,
                    steps = 13,
                    enabled = enabled && mqttOnline,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (mqttOnline) {
                    Text("运行模式", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        acModes.forEach { (wire, label) ->
                            FilterChip(
                                selected = s?.mode == wire,
                                onClick = { onCommand(DeviceControlCommand.SetAcMode(wire)) },
                                label = { Text(label) },
                            )
                        }
                    }
                    Text("送风档位", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        acFanLevels.forEach { (wire, label) ->
                            FilterChip(
                                selected = s?.fanSpeed == wire,
                                onClick = { onCommand(DeviceControlCommand.SetAcFanSpeed(wire)) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
                Text(
                    "运行：${if (s?.power == true) "开" else "关"} · 模式 ${s?.mode ?: "cool"} · 风 ${s?.fanSpeed ?: "auto"}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun LightPowerRow(on: Boolean, enabled: Boolean, onCommand: (DeviceControlCommand) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ZhijiaButton(onClick = { onCommand(DeviceControlCommand.SetPower(true)) }, enabled = enabled) { Text("开灯") }
        ZhijiaOutlinedButton(onClick = { onCommand(DeviceControlCommand.SetPower(false)) }, enabled = enabled) { Text("关灯") }
    }
    Text("状态：${if (on) "亮" else "灭"}", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun BrightnessColorTempSliders(
    enabled: Boolean,
    brightness: Float,
    colorTemp: Float,
    stateKey: String,
    onCommand: (DeviceControlCommand) -> Unit,
) {
    var bright by remember(stateKey) { mutableFloatStateOf(brightness) }
    var kelvin by remember(stateKey) { mutableFloatStateOf(colorTemp) }
    Text("亮度 ${bright.toInt()}%", style = MaterialTheme.typography.bodySmall)
    Slider(
        value = bright,
        onValueChange = { bright = it },
        onValueChangeFinished = { onCommand(DeviceControlCommand.SetBrightness(bright.toInt())) },
        valueRange = 1f..100f,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    )
    Text("色温 ${kelvin.toInt()}K", style = MaterialTheme.typography.bodySmall)
    Slider(
        value = kelvin,
        onValueChange = { kelvin = it },
        onValueChangeFinished = { onCommand(DeviceControlCommand.SetColorTemp(kelvin.toInt())) },
        valueRange = 2700f..6500f,
        steps = 37,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
    )
}

private val acModes = listOf(
    "cool" to "制冷",
    "heat" to "制热",
    "fan" to "送风",
    "dry" to "除湿",
    "auto" to "自动",
)

private val acFanLevels = listOf(
    "auto" to "自动",
    "low" to "低",
    "medium" to "中",
    "high" to "高",
)