package com.zhijia.app.ui.commission

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhijia.app.R
import com.zhijia.app.ui.theme.CoShellFieldFill
import com.zhijia.app.ui.theme.CoShellInk
import com.zhijia.app.ui.theme.CoShellMint
import com.zhijia.app.ui.theme.ZhijiaButton
import com.zhijia.app.ui.theme.ZhijiaMainTabPageTitle

@Composable
fun DeviceMissingPanel(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.err_device_not_found),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        ZhijiaButton(onClick = onBack) {
            Text(stringResource(R.string.back))
        }
    }
}

@Composable
fun LockControlPanel(
    unlocked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.device_control_lock),
            style = MaterialTheme.typography.titleMedium,
        )
        ZhijiaButton(
            onClick = onToggle,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (unlocked) {
                    stringResource(R.string.device_lock_action_lock)
                } else {
                    stringResource(R.string.device_lock_action_unlock)
                },
            )
        }
    }
}

@Composable
fun LightPowerPanel(
    powerOn: Boolean,
    onPowerOn: () -> Unit,
    onPowerOff: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.device_control_light),
            style = MaterialTheme.typography.titleMedium,
        )
        RowSwitchPower(powerOn = powerOn, onPowerOn = onPowerOn, onPowerOff = onPowerOff)
    }
}

@Composable
private fun RowSwitchPower(
    powerOn: Boolean,
    onPowerOn: () -> Unit,
    onPowerOff: () -> Unit,
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(if (powerOn) R.string.device_light_on else R.string.device_light_off))
        Switch(
            checked = powerOn,
            onCheckedChange = { on -> if (on) onPowerOn() else onPowerOff() },
            colors = SwitchDefaults.colors(checkedTrackColor = CoShellMint),
        )
    }
}

@Composable
fun LightBrightnessPanel(
    powerOn: Boolean,
    brightness: Int,
    onBrightness: (Int) -> Unit,
    onPowerOn: () -> Unit,
    onPowerOff: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.device_light_intensity),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.fillMaxWidth(),
        )
        CoShellVerticalBrightnessBar(
            percent = if (powerOn) brightness else 0,
            interactionEnabled = powerOn,
            onPercentChange = { value ->
                if (!powerOn) onPowerOn()
                onBrightness(value.coerceIn(1, 100))
            },
        )
        RowSwitchPower(powerOn = powerOn, onPowerOn = onPowerOn, onPowerOff = onPowerOff)
    }
}

@Composable
fun CoShellVerticalBrightnessBar(
    percent: Int,
    interactionEnabled: Boolean,
    onPercentChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = (percent.coerceIn(0, 100) / 100f)
    val showLevel = percent > 0
    Box(
        modifier = modifier
            .width(80.dp)
            .height(220.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(CoShellFieldFill)
            .pointerInput(interactionEnabled) {
                if (!interactionEnabled) return@pointerInput
                fun yToPercent(y: Float): Int {
                    val p = (1f - (y / size.height)).coerceIn(0f, 1f)
                    return (p * 99f + 1f).toInt()
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onPercentChange(yToPercent(down.position.y))
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { change ->
                            if (change.pressed && change.positionChanged()) {
                                onPercentChange(yToPercent(change.position.y))
                                change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(fraction.coerceAtLeast(if (showLevel) 0.05f else 0f))
                .align(Alignment.BottomCenter)
                .background(if (showLevel && interactionEnabled) CoShellMint else CoShellFieldFill.copy(alpha = if (showLevel) 0.35f else 1f)),
        )
        Text(
            text = when {
                interactionEnabled -> "$percent%"
                showLevel -> "$percent%"
                else -> "—"
            },
            fontWeight = FontWeight.SemiBold,
            color = if (fraction > 0.45f && showLevel) CoShellInk else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun AirConditionerControlPanel(
    powerOn: Boolean,
    targetTemp: Int,
    onTargetTemp: (Int) -> Unit,
    onPowerChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 拖动过程中只更新本地显示，松手后再下发 MQTT，避免一秒内刷屏导致设备端发布队列溢出。
    var sliderTemp by remember(targetTemp) { mutableIntStateOf(targetTemp) }
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.device_ac_power), style = MaterialTheme.typography.titleMedium)
            Switch(
                checked = powerOn,
                onCheckedChange = onPowerChange,
                colors = SwitchDefaults.colors(checkedTrackColor = CoShellMint),
            )
        }
        Text(
            text = "$sliderTemp°",
            style = ZhijiaMainTabPageTitle.copy(fontSize = 56.sp, lineHeight = 64.sp),
        )
        Text(
            text = stringResource(R.string.device_ac_adjust),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
        Slider(
            value = sliderTemp.toFloat(),
            onValueChange = { sliderTemp = it.toInt() },
            onValueChangeFinished = { onTargetTemp(sliderTemp) },
            valueRange = 16f..30f,
            steps = 13,
            enabled = powerOn,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = CoShellMint,
                activeTrackColor = CoShellMint,
            ),
        )
    }
}