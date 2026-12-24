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
import com.zhijia.app.ui.theme.ZhijiaNestedTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zhijia.app.R
import com.zhijia.app.data.deviceprogram.ZhijiaBleProtocol
import com.zhijia.app.di.GraphFactory
import com.zhijia.app.di.LocalAppGraph
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.zhijia.app.ui.auth.InlineError
import com.zhijia.app.ui.theme.CoShellInk
import com.zhijia.app.ui.theme.CoShellMint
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
                ZhijiaBleProtocol.DEFAULT_SLOT_ID,
                name,
                typeWire,
            )
        },
    )
    Scaffold(
        topBar = { ZhijiaNestedTopAppBar(title = { Text(stringResource(R.string.ble_cloud_bind_title)) }) },
    ) { padding ->
        BleCloudProvisionContent(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            viewModel = viewModel,
            onOpenDevice = onOpenDevice,
            onBack = onBack,
            useSheetButtons = false,
        )
    }
}

/**
 * 蓝牙连云绑定 UI（进度、错误、成功后打开设备）。
 * 添加设备弹层与整页路由共用；逻辑仍在 [BleCloudProvisionViewModel]。
 */
@Composable
fun BleCloudProvisionContent(
    viewModel: BleCloudProvisionViewModel,
    onOpenDevice: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    useSheetButtons: Boolean = true,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(viewModel.deviceName, style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.ble_cloud_bind_hint),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (viewModel.loading) {
            CircularProgressIndicator()
            Text(viewModel.phaseText)
        }
        viewModel.error?.let { InlineError(it) }
        val sheetButtonShape = RoundedCornerShape(8.dp)
        val sheetButtonColors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = CoShellMint,
            contentColor = CoShellInk,
        )
        viewModel.boundDeviceId?.let { deviceId ->
            val openModifier = Modifier.fillMaxWidth()
            if (useSheetButtons) {
                ZhijiaButton(
                    onClick = { onOpenDevice(deviceId) },
                    modifier = openModifier.height(44.dp),
                    shape = sheetButtonShape,
                    colors = sheetButtonColors,
                ) {
                    Text(stringResource(R.string.ble_cloud_open_device))
                }
            } else {
                ZhijiaButton(onClick = { onOpenDevice(deviceId) }, modifier = openModifier) {
                    Text(stringResource(R.string.ble_cloud_open_device))
                }
            }
        }
        val backModifier = Modifier.fillMaxWidth()
        if (useSheetButtons) {
            ZhijiaButton(
                onClick = onBack,
                modifier = backModifier.height(44.dp),
                shape = sheetButtonShape,
                colors = sheetButtonColors,
            ) {
                Text(stringResource(R.string.back))
            }
        } else {
            ZhijiaButton(onClick = onBack, modifier = backModifier) {
                Text(stringResource(R.string.back))
            }
        }
    }
}