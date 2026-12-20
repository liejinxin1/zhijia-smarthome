package com.zhijia.app.ui.component.tsl

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhijia.app.data.model.tsl.AccessMode
import com.zhijia.app.data.model.tsl.ActionSpec
import com.zhijia.app.data.model.tsl.DataType
import com.zhijia.app.data.model.tsl.PropertySpec
import com.zhijia.app.data.model.tsl.ThingSpec
import kotlin.math.roundToInt
import com.zhijia.app.ui.theme.ZhijiaButton
import com.zhijia.app.ui.theme.ZhijiaOutlinedButton

/**
 * 通用物模型动态控制与读数面板。
 *
 * 依据设备物模型（ThingSpec）自动对属性进行分类渲染：
 * 1. 只读指标类（温湿度、电量、功率、光照）：渲染为数字仪表卡片组；
 * 2. 布尔可写类（电源开关、通断）：渲染为大号交互开关卡片；
 * 3. 数值可写类（亮度、设定温度、窗帘开合）：渲染为带刻度的无级滑块；
 * 4. 枚举可写类（运行模式、风速）：渲染为单选分段标签组；
 * 5. 设备动作行为（开锁、全开窗帘）：渲染为一键指令按钮。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TslDynamicPanel(
    spec: ThingSpec,
    liveValues: Map<String, Any?>,
    onPropertyChange: (propertyId: String, newValue: Any) -> Unit,
    onActionTrigger: (actionId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val readOnlyProps = spec.properties.filter { it.access == AccessMode.ReadOnly }
    val writableProps = spec.properties.filter { it.access == AccessMode.ReadWrite }
    val actions = spec.actions

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. 只读指标读数看板（如温湿度、功率、电量）
        if (readOnlyProps.isNotEmpty()) {
            Text(
                text = "实时状态与环境数据",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                readOnlyProps.forEach { prop ->
                    MetricCard(
                        spec = prop,
                        value = liveValues[prop.id],
                        modifier = Modifier.widthIn(min = 100.dp),
                    )
                }
            }
        }

        // 2. 交互控制类属性（开关、滑块、模式选择）
        if (writableProps.isNotEmpty()) {
            Text(
                text = "设备控制",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp),
            )
            writableProps.forEach { prop ->
                when (val type = prop.type) {
                    is DataType.Boolean -> {
                        SwitchControlCard(
                            spec = prop,
                            value = liveValues[prop.id] == true || liveValues[prop.id]?.toString() == "true",
                            onToggle = { onPropertyChange(prop.id, it) },
                        )
                    }

                    is DataType.Integer -> {
                        val num = (liveValues[prop.id] as? Number)?.toInt() ?: type.min ?: 0
                        IntSliderControlCard(
                            spec = prop,
                            type = type,
                            currentValue = num,
                            onValueChange = { onPropertyChange(prop.id, it) },
                        )
                    }

                    is DataType.Float -> {
                        val num = (liveValues[prop.id] as? Number)?.toFloat() ?: type.min ?: 0f
                        FloatSliderControlCard(
                            spec = prop,
                            type = type,
                            currentValue = num,
                            onValueChange = { onPropertyChange(prop.id, it) },
                        )
                    }

                    is DataType.Enum -> {
                        val cur = liveValues[prop.id]?.toString().orEmpty()
                        EnumSelectorCard(
                            spec = prop,
                            type = type,
                            selected = cur,
                            onSelect = { onPropertyChange(prop.id, it) },
                        )
                    }

                    is DataType.String -> Unit
                }
            }
        }

        // 3. 设备指令行为（Action 调用）
        if (actions.isNotEmpty()) {
            Text(
                text = "快捷指令",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                actions.forEach { action ->
                    ActionButton(
                        spec = action,
                        onClick = { onActionTrigger(action.id) },
                    )
                }
            }
        }
    }
}

/**
 * 只读指标数据卡片
 */
@Composable
private fun MetricCard(
    spec: PropertySpec,
    value: Any?,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        ),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = spec.name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val displayValue = formatMetricValue(value, spec)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = displayValue,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!spec.unit.isNullOrBlank() && displayValue != "--") {
                    Text(
                        text = " " + spec.unit,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }
        }
    }
}

/**
 * 布尔值开关卡片（电源、布防等）
 */
@Composable
private fun SwitchControlCard(
    spec: PropertySpec,
    value: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(text = spec.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (value) "已开启" else "已关闭",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (value) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = value,
                onCheckedChange = onToggle,
            )
        }
    }
}

/**
 * 整数滑块调节卡片（亮度、色温、窗帘行程）
 */
@Composable
private fun IntSliderControlCard(
    spec: PropertySpec,
    type: DataType.Integer,
    currentValue: Int,
    onValueChange: (Int) -> Unit,
) {
    val min = (type.min ?: 0).toFloat()
    val max = (type.max ?: 100).toFloat()
    var sliderValue by remember(currentValue) { mutableFloatStateOf(currentValue.toFloat()) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = spec.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${sliderValue.roundToInt()} ${spec.unit.orEmpty()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(
                value = sliderValue.coerceIn(min, max),
                onValueChange = { sliderValue = it },
                onValueChangeFinished = { onValueChange(sliderValue.roundToInt()) },
                valueRange = min..max,
                steps = if (type.step > 1) ((max - min) / type.step).toInt() - 1 else 0,
            )
        }
    }
}

/**
 * 浮点数滑块调节卡片（设定温度等）
 */
@Composable
private fun FloatSliderControlCard(
    spec: PropertySpec,
    type: DataType.Float,
    currentValue: Float,
    onValueChange: (Float) -> Unit,
) {
    val min = type.min ?: 16f
    val max = type.max ?: 30f
    var sliderValue by remember(currentValue) { mutableFloatStateOf(currentValue) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = spec.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = String.format("%.1f %s", sliderValue, spec.unit.orEmpty()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(
                value = sliderValue.coerceIn(min, max),
                onValueChange = { sliderValue = it },
                onValueChangeFinished = {
                    val rounded = (sliderValue * 2).roundToInt() / 2f
                    onValueChange(rounded)
                },
                valueRange = min..max,
            )
        }
    }
}

/**
 * 枚举单选分段卡片（模式切换、风速）
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EnumSelectorCard(
    spec: PropertySpec,
    type: DataType.Enum,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = spec.name, style = MaterialTheme.typography.titleMedium)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                type.options.forEach { option ->
                    FilterChip(
                        selected = selected == option.value,
                        onClick = { onSelect(option.value) },
                        label = { Text(option.label) },
                    )
                }
            }
        }
    }
}

/**
 * 动作行为按钮
 */
@Composable
private fun ActionButton(
    spec: ActionSpec,
    onClick: () -> Unit,
) {
    if (spec.isDangerous) {
        ZhijiaButton(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
        ) {
            Text(spec.name)
        }
    } else {
        ZhijiaOutlinedButton(onClick = onClick) {
            Text(spec.name)
        }
    }
}

private fun formatMetricValue(value: Any?, spec: PropertySpec): String {
    if (value == null) return "--"
    if (spec.type is DataType.Boolean) {
        val b = value == true || value.toString() == "true"
        return when (spec.id) {
            "locked" -> if (b) "已反锁" else "未反锁"
            "door_open" -> if (b) "门开着" else "门已关"
            "presence" -> if (b) "有人移动" else "静止无人"
            else -> if (b) "开启" else "关闭"
        }
    }
    if (value is Number) {
        return if (spec.type is DataType.Integer) {
            value.toInt().toString()
        } else {
            String.format("%.1f", value.toFloat())
        }
    }
    return value.toString()
}

