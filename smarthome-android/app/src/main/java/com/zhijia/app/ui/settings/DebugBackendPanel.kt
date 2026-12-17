package com.zhijia.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.data.lab.BackendMode

@Composable
fun DebugBackendPanel(
    mode: BackendMode,
    onMode: (BackendMode) -> Unit,
    httpPort: String,
    onHttpPort: (String) -> Unit,
    labHost: String,
    onLabHost: (String) -> Unit,
    mqttPort: String,
    onMqttPort: (String) -> Unit,
    apiBasePreview: String,
    backendApplied: Boolean,
    mqttStatusBanner: String?,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_debug_backend_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.settings_debug_backend_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BackendModeRow(
                label = stringResource(R.string.settings_backend_mock),
                selected = mode == BackendMode.MOCK_BUILTIN,
                onClick = { onMode(BackendMode.MOCK_BUILTIN) },
            )
            BackendModeRow(
                label = stringResource(R.string.settings_backend_lab),
                selected = mode == BackendMode.LOCAL_FAKE_CLOUD,
                onClick = { onMode(BackendMode.LOCAL_FAKE_CLOUD) },
            )
            if (mode == BackendMode.LOCAL_FAKE_CLOUD) {
                OutlinedTextField(
                    value = labHost,
                    onValueChange = { raw ->
                        onLabHost(
                            raw.filter { ch -> ch.isDigit() || ch == '.' }.take(45),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.settings_lab_host)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = httpPort,
                    onValueChange = { onHttpPort(it.filter { ch -> ch.isDigit() }.take(5)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.settings_http_port)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = mqttPort,
                    onValueChange = { onMqttPort(it.filter { ch -> ch.isDigit() }.take(5)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.settings_mqtt_port)) },
                    singleLine = true,
                )
                Text(
                    text = stringResource(R.string.settings_api_base_preview, apiBasePreview),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_backend_hot_reload_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (backendApplied) {
                    Text(
                        text = stringResource(R.string.settings_backend_applied),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                mqttStatusBanner?.let { banner ->
                    Text(
                        text = banner,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
fun AuthLabHostStrip(
    labHost: String,
    onLabHost: (String) -> Unit,
    apiBasePreview: String,
    backendApplied: Boolean,
    onOpenFullDebug: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.auth_lab_strip_title),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.auth_lab_strip_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = labHost,
                onValueChange = { raw ->
                    onLabHost(
                        raw.filter { ch -> ch.isDigit() || ch == '.' }.take(45),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.settings_lab_host)) },
                singleLine = true,
            )
            Text(
                text = stringResource(R.string.settings_api_base_preview, apiBasePreview),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (backendApplied) {
                Text(
                    text = stringResource(R.string.settings_backend_applied),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            onOpenFullDebug?.let { open ->
                Text(
                    text = stringResource(R.string.auth_open_debug_lab),
                    modifier = Modifier
                        .clickable(onClick = open)
                        .padding(vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun BackendModeRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (selected) {
            Text(stringResource(R.string.settings_backend_selected), style = MaterialTheme.typography.labelLarge)
        }
    }
}
