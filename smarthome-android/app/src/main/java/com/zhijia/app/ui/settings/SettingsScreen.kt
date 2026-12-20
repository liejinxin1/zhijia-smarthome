package com.zhijia.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zhijia.app.BuildConfig
import com.zhijia.app.R
import com.zhijia.app.data.lab.BackendMode
import com.zhijia.app.di.LocalAppGraph
import com.zhijia.app.ui.theme.ZhijiaMainTabPageTitle
import com.zhijia.app.ui.theme.ZhijiaTheme
import com.zhijia.app.ui.theme.ZhijiaButton

@Composable
fun SettingsScreen(
    homeName: String,
    accountLabel: String,
    simulatedDevices: Boolean,
    onSimulatedDevices: (Boolean) -> Unit,
    onOpenAccount: () -> Unit,
    backendMode: BackendMode? = null,
    onBackendMode: ((BackendMode) -> Unit)? = null,
    httpPort: String = "",
    onHttpPort: ((String) -> Unit)? = null,
    labHost: String = "",
    onLabHost: ((String) -> Unit)? = null,
    mqttPort: String = "",
    onMqttPort: ((String) -> Unit)? = null,
    apiBasePreview: String? = null,
    backendApplied: Boolean = false,
    mqttStatusBanner: String? = null,
    @StringRes screenTitleRes: Int = R.string.settings_title,
    @StringRes screenSubtitleRes: Int = R.string.settings_subtitle,
    modifier: Modifier = Modifier,
) {
    val graph = if (BuildConfig.DEBUG) LocalAppGraph.current else null
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(screenTitleRes),
                style = if (screenTitleRes == R.string.tab_profile) {
                    ZhijiaMainTabPageTitle
                } else {
                    MaterialTheme.typography.headlineMedium
                },
            )
            Text(
                text = stringResource(screenSubtitleRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (BuildConfig.DEBUG && backendMode != null && onBackendMode != null) {
            DebugBackendPanel(
                mode = backendMode,
                onMode = onBackendMode,
                httpPort = httpPort,
                onHttpPort = { onHttpPort?.invoke(it) ?: Unit },
                labHost = labHost,
                onLabHost = { onLabHost?.invoke(it) ?: Unit },
                mqttPort = mqttPort,
                onMqttPort = { onMqttPort?.invoke(it) ?: Unit },
                apiBasePreview = apiBasePreview.orEmpty(),
                backendApplied = backendApplied,
                mqttStatusBanner = mqttStatusBanner,
            )
        }
        InfoCard(
            title = stringResource(R.string.settings_about_title),
            body = stringResource(R.string.settings_about_body),
        )
        InfoCard(
            title = stringResource(R.string.settings_data_title),
            body = stringResource(R.string.settings_data_body),
        )
        SimulatorCard(
            enabled = simulatedDevices,
            onEnabled = onSimulatedDevices,
        )
        if (BuildConfig.DEBUG && graph != null) {
            InfoCard(
                title = stringResource(R.string.device_program_title),
                body = stringResource(R.string.device_program_settings_body),
            )
            ZhijiaButton(onClick = { graph.enterDeviceProgramMode() }) {
                Text(stringResource(R.string.device_program_enter))
            }
        }
        InfoCard(
            title = stringResource(R.string.settings_account_title),
            body = stringResource(R.string.settings_signed_in_as, accountLabel) +
                "\n" + stringResource(R.string.settings_home_line, homeName) +
                "\n" + stringResource(R.string.settings_account_body),
            onClick = onOpenAccount,
        )
        InfoCard(
            title = stringResource(R.string.settings_version_title),
            body = stringResource(R.string.settings_version_body, BuildConfig.VERSION_NAME),
        )
    }
}

@Composable
private fun InfoCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SimulatorCard(
    enabled: Boolean,
    onEnabled: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_simulator_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.settings_simulator_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onEnabled,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    ZhijiaTheme {
        SettingsScreen(
            homeName = "示范家庭",
            accountLabel = "138****8000",
            simulatedDevices = true,
            onSimulatedDevices = {},
            onOpenAccount = {},
            backendMode = BackendMode.LOCAL_FAKE_CLOUD,
            onBackendMode = {},
            httpPort = "18080",
            labHost = "10.0.2.2",
            mqttPort = "1884",
            apiBasePreview = "http://10.0.2.2:18080/v1/",
        )
    }
}
