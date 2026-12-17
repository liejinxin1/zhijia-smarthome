package com.zhijia.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.data.api.model.OtpChannel
import com.zhijia.app.ui.settings.AuthLabHostStrip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IdentifierScreen(
    channel: String,
    destination: String,
    loading: Boolean,
    error: String?,
    onChannel: (String) -> Unit,
    onDestination: (String) -> Unit,
    onSend: () -> Unit,
    onBack: () -> Unit,
    showLabHostStrip: Boolean = false,
    labHost: String = "",
    onLabHost: (String) -> Unit = {},
    apiBasePreview: String = "",
    backendApplied: Boolean = false,
    onOpenFullDebug: (() -> Unit)? = null,
) {
    val phone = channel == OtpChannel.SMS
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.identifier_title)) },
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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = phone,
                    onClick = { onChannel(OtpChannel.SMS) },
                    label = { Text(stringResource(R.string.channel_phone)) },
                )
                FilterChip(
                    selected = !phone,
                    onClick = { onChannel(OtpChannel.EMAIL) },
                    label = { Text(stringResource(R.string.channel_email)) },
                )
            }
            OutlinedTextField(
                value = destination,
                onValueChange = onDestination,
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(
                        stringResource(
                            if (phone) R.string.identifier_phone_label else R.string.identifier_email_label,
                        ),
                    )
                },
                placeholder = {
                    Text(
                        stringResource(
                            if (phone) R.string.identifier_phone_hint else R.string.identifier_email_hint,
                        ),
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (phone) KeyboardType.Phone else KeyboardType.Email,
                ),
            )
            Text(
                text = stringResource(R.string.identifier_register_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (showLabHostStrip) {
                AuthLabHostStrip(
                    labHost = labHost,
                    onLabHost = onLabHost,
                    apiBasePreview = apiBasePreview,
                    backendApplied = backendApplied,
                    onOpenFullDebug = onOpenFullDebug,
                )
            }
            InlineError(error)
            LoadingButton(
                label = stringResource(R.string.identifier_send),
                loading = loading,
                enabled = destination.isNotBlank(),
                onClick = onSend,
            )
        }
    }
}
