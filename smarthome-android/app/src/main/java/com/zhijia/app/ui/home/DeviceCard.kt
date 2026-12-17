package com.zhijia.app.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Curtains
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.data.model.Device
import com.zhijia.app.data.model.DeviceKind

@Composable
fun DeviceCard(
    device: Device,
    onPowerChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val status = stringResource(
        if (device.online) R.string.status_online else R.string.status_offline,
    )
    val switchDescription = stringResource(R.string.device_switch_cd, device.name)
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = if (device.online) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            ) {
                Icon(
                    imageVector = device.kind.icon(),
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp),
                    tint = if (device.online) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp),
            ) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.device_meta, device.room, status),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (device.online) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                )
            }
            Switch(
                checked = device.isOn,
                onCheckedChange = onPowerChange,
                enabled = device.online,
                modifier = Modifier.semantics { contentDescription = switchDescription },
            )
        }
    }
}

private fun DeviceKind.icon(): ImageVector = when (this) {
    DeviceKind.Light -> Icons.Filled.Lightbulb
    DeviceKind.AirConditioner -> Icons.Filled.AcUnit
    DeviceKind.Curtain -> Icons.Filled.Curtains
    DeviceKind.Sensor -> Icons.Filled.Sensors
    DeviceKind.Outlet -> Icons.Filled.Power
}
