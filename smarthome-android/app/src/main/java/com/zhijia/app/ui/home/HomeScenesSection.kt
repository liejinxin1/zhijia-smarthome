package com.zhijia.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.zhijia.app.data.model.Scene
import com.zhijia.app.data.model.SceneIcon
import com.zhijia.app.ui.theme.CoShellCardIconBadge
import com.zhijia.app.ui.theme.CoShellMint

@Composable
fun HomeSceneRow(
    scene: Scene,
    onActivate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onActivate),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoShellCardIconBadge(
                    icon = scene.icon.homeImage(),
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(scene.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        scene.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = false,
                onCheckedChange = { onActivate() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = CoShellMint,
                ),
            )
        }
    }
}

fun SceneIcon.homeImage(): ImageVector = when (this) {
    SceneIcon.Morning -> Icons.Filled.WbSunny
    SceneIcon.Night -> Icons.Filled.Nightlight
    SceneIcon.Custom -> Icons.Filled.Science
    SceneIcon.Arrive -> Icons.Filled.Home
    SceneIcon.Leave -> Icons.Filled.DoorFront
    SceneIcon.Sleep -> Icons.Filled.Bedtime
    SceneIcon.Movie -> Icons.Filled.Movie
}