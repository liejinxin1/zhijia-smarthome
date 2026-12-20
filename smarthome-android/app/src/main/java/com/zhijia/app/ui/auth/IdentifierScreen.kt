package com.zhijia.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.data.api.model.OtpChannel
import com.zhijia.app.ui.settings.AuthLabHostStrip
import com.zhijia.app.ui.theme.ZhijiaTheme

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
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
                AuthBrandRow(modifier = Modifier.padding(start = 4.dp))
            }
            Spacer(modifier = Modifier.height(28.dp))
            AuthFlowTitle(text = stringResource(R.string.identifier_title))
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.identifier_register_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = phone,
                    onClick = { onChannel(OtpChannel.SMS) },
                    label = { Text(stringResource(R.string.channel_phone)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
                FilterChip(
                    selected = !phone,
                    onClick = { onChannel(OtpChannel.EMAIL) },
                    label = { Text(stringResource(R.string.channel_email)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            AuthFilledTextField(
                value = destination,
                onValueChange = onDestination,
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
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (phone) KeyboardType.Phone else KeyboardType.Email,
                ),
            )
            if (showLabHostStrip) {
                Spacer(modifier = Modifier.height(16.dp))
                AuthLabHostStrip(
                    labHost = labHost,
                    onLabHost = onLabHost,
                    apiBasePreview = apiBasePreview,
                    backendApplied = backendApplied,
                    onOpenFullDebug = onOpenFullDebug,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            InlineError(error)
            Spacer(modifier = Modifier.weight(1f))
            LoadingButton(
                label = stringResource(R.string.identifier_send),
                loading = loading,
                enabled = destination.isNotBlank(),
                onClick = onSend,
                modifier = Modifier.padding(bottom = 28.dp),
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 780, widthDp = 360)
@Composable
private fun IdentifierScreenPreview() {
    ZhijiaTheme {
        IdentifierScreen(
            channel = OtpChannel.SMS,
            destination = "",
            loading = false,
            error = null,
            onChannel = {},
            onDestination = {},
            onSend = {},
            onBack = {},
        )
    }
}