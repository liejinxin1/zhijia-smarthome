package com.zhijia.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.zhijia.app.ui.theme.CoShellMint

data class FrequentDeviceUi(
    val id: String,
    val title: String,
    val subtitle: String,
    val online: Boolean,
    val powerOn: Boolean,
    val icon: ImageVector,
    val switchEnabled: Boolean,
)

@Composable
fun FrequentDeviceGridCard(
    device: FrequentDeviceUi,
    onOpen: () -> Unit,
    onPowerChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val switchDescription = stringResource(R.string.device_switch_cd, device.title)
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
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
                        imageVector = device.icon,
                        contentDescription = null,
                        modifier = Modifier.padding(8.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Switch(
                    checked = device.powerOn,
                    onCheckedChange = onPowerChange,
                    enabled = device.switchEnabled,
                    modifier = Modifier.semantics { contentDescription = switchDescription },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = CoShellMint,
                    ),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpen),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(device.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    device.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

fun cloudDeviceIcon(deviceId: String): ImageVector {
    val id = deviceId.lowercase()
    return when {
        id.startsWith("light-") -> Icons.Filled.Lightbulb
        id.startsWith("lock-") -> Icons.Filled.Lock
        id.startsWith("ac-") -> Icons.Filled.AcUnit
        id.startsWith("sensor-") -> Icons.Filled.Sensors
        else -> Icons.Filled.Power
    }
}