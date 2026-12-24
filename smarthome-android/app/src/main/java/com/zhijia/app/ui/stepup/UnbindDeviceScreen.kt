package com.zhijia.app.ui.stepup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.zhijia.app.ui.theme.ZhijiaNestedTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhijia.app.R
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.di.GraphFactory
import com.zhijia.app.di.LocalAppGraph
import com.zhijia.app.ui.auth.InlineError

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnbindDeviceScreen(
    onBack: () -> Unit,
    onPick: (deviceId: String, displayName: String) -> Unit,
) {
    val graph = LocalAppGraph.current
    val viewModel: UnbindDeviceViewModel = viewModel(
        factory = GraphFactory {
            UnbindDeviceViewModel(graph.session, { graph.commissioning }, graph.presentation, graph.messages)
        },
    )
    val devices = viewModel.devices
    Scaffold(
        topBar = {
            ZhijiaNestedTopAppBar(
                title = { Text(stringResource(R.string.unbind_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.unbind_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            InlineError(viewModel.error)
            if (viewModel.loading) {
                Text("正在加载设备列表…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            devices.forEach { device: CloudDevice ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(device.id, viewModel.displayName(device)) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(viewModel.displayName(device), style = MaterialTheme.typography.titleMedium)
                        Text(
                            device.id,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
