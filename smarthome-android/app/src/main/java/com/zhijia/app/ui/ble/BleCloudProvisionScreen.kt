package com.zhijia.app.ui.ble

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhijia.app.R
import com.zhijia.app.di.GraphFactory
import com.zhijia.app.di.LocalAppGraph
import com.zhijia.app.ui.auth.InlineError
import com.zhijia.app.ui.theme.ZhijiaButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BleCloudProvisionScreen(
    address: String,
    name: String,
    typeWire: String,
    onOpenDevice: (String) -> Unit,
    onBack: () -> Unit,
) {
    val graph = LocalAppGraph.current
    val viewModel: BleCloudProvisionViewModel = viewModel(
        factory = GraphFactory {
            BleCloudProvisionViewModel(
                com.zhijia.app.data.ble.BleCloudProvisionRepository(
                    graph.session,
                    graph::deviceProgramCloudProvisioner,
                ),
                graph.messages,
                address,
                name,
                typeWire,
            )
        },
    )
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.ble_cloud_bind_title)) }) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.ble_cloud_bind_hint),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (viewModel.loading) {
                CircularProgressIndicator()
                Text(viewModel.phaseText)
            }
            viewModel.error?.let { InlineError(it) }
            viewModel.boundDeviceId?.let { deviceId ->
                ZhijiaButton(
                    onClick = { onOpenDevice(deviceId) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.ble_cloud_open_device))
                }
            }
            ZhijiaButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.back))
            }
        }
    }
}