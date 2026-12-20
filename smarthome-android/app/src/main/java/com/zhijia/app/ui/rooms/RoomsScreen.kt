package com.zhijia.app.ui.rooms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.ui.theme.ZhijiaMainTabPageTitle
import com.zhijia.app.ui.theme.ZhijiaTheme

data class RoomGroup(
    val roomName: String,
    val deviceNames: List<String>,
)

@Composable
fun RoomsScreen(
    groups: List<RoomGroup>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Text(
            text = stringResource(R.string.rooms_title),
            style = ZhijiaMainTabPageTitle,
            modifier = Modifier.padding(top = 20.dp, bottom = 16.dp),
        )
        if (groups.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.rooms_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(groups, key = { it.roomName }) { group ->
                    RoomGroupCard(group = group)
                }
            }
        }
    }
}

@Composable
private fun RoomGroupCard(group: RoomGroup) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = group.roomName,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.rooms_device_count, group.deviceNames.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            group.deviceNames.forEach { name ->
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RoomsScreenPreview() {
    ZhijiaTheme {
        RoomsScreen(
            groups = listOf(
                RoomGroup("客厅", listOf("客厅主灯", "智能门锁")),
                RoomGroup("主卧", listOf("主卧空调")),
            ),
        )
    }
}