package com.zhijia.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.data.api.model.SessionInfo
import com.zhijia.app.data.time.ShanghaiTime
import com.zhijia.app.ui.auth.InlineError
import com.zhijia.app.ui.theme.ZhijiaOutlinedButton
import com.zhijia.app.ui.theme.ZhijiaTextButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSecurityScreen(
    accountLabel: String,
    homeName: String,
    sessions: List<SessionInfo>,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onKick: (SessionInfo) -> Unit,
    onLogout: () -> Unit,
    onUnbind: () -> Unit,
    onDeleteHome: () -> Unit,
) {
    var pendingKick by remember { mutableStateOf<String?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val kickTarget = sessions.find { it.id == pendingKick }

    Scaffold(
        topBar = {
            ZhijiaNestedTopAppBar(
                title = { Text(stringResource(R.string.account_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    ZhijiaTextButton(onClick = onRefresh, enabled = !loading) {
                        Text(stringResource(R.string.account_refresh))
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
                text = stringResource(R.string.settings_signed_in_as, accountLabel),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = stringResource(R.string.settings_home_line, homeName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(stringResource(R.string.account_sessions), style = MaterialTheme.typography.titleMedium)
            if (sessions.isEmpty()) {
                Text(
                    stringResource(R.string.account_empty_sessions),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            sessions.forEach { item ->
                SessionCard(item = item, onKick = { pendingKick = item.id })
            }
            InlineError(error)
            ZhijiaOutlinedButton(onClick = { confirmLogout = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.account_logout))
            }
            DangerCard(
                title = stringResource(R.string.account_unbind),
                body = stringResource(R.string.account_unbind_body),
                action = stringResource(R.string.account_unbind),
                onClick = onUnbind,
            )
            DangerCard(
                title = stringResource(R.string.account_delete_home),
                body = stringResource(R.string.account_delete_body),
                action = stringResource(R.string.account_delete_home),
                onClick = { confirmDelete = true },
            )
        }
    }

    if (kickTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingKick = null },
            title = { Text(stringResource(R.string.account_kick_title)) },
            text = {
                Text(stringResource(R.string.account_kick_body, kickTarget.deviceName ?: kickTarget.deviceId))
            },
            confirmButton = {
                ZhijiaTextButton(onClick = {
                    pendingKick = null
                    onKick(kickTarget)
                }) { Text(stringResource(R.string.account_kick_confirm)) }
            },
            dismissButton = {
                ZhijiaTextButton(onClick = { pendingKick = null }) { Text(stringResource(R.string.account_cancel)) }
            },
        )
    }
    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text(stringResource(R.string.account_logout_title)) },
            text = { Text(stringResource(R.string.account_logout_body)) },
            confirmButton = {
                ZhijiaTextButton(onClick = {
                    confirmLogout = false
                    onLogout()
                }) { Text(stringResource(R.string.account_logout)) }
            },
            dismissButton = {
                ZhijiaTextButton(onClick = { confirmLogout = false }) { Text(stringResource(R.string.account_cancel)) }
            },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.account_delete_home)) },
            text = { Text(stringResource(R.string.account_delete_body)) },
            confirmButton = {
                ZhijiaTextButton(onClick = {
                    confirmDelete = false
                    onDeleteHome()
                }) { Text(stringResource(R.string.account_delete_confirm)) }
            },
            dismissButton = {
                ZhijiaTextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.account_cancel)) }
            },
        )
    }
}

@Composable
private fun SessionCard(item: SessionInfo, onKick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.deviceName ?: item.deviceId, style = MaterialTheme.typography.titleMedium)
                if (item.isCurrent) {
                    Text(
                        stringResource(R.string.account_current),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            Text(
                stringResource(R.string.account_last_seen, ShanghaiTime.format(item.lastSeenAt)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ZhijiaTextButton(onClick = onKick) {
                Text(
                    stringResource(
                        if (item.isCurrent) R.string.account_kick_self else R.string.account_kick,
                    ),
                )
            }
        }
    }
}

@Composable
private fun DangerCard(
    title: String,
    body: String,
    action: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ZhijiaTextButton(onClick = onClick) { Text(action) }
        }
    }
}
