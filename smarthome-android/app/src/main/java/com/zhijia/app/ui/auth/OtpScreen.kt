package com.zhijia.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.zhijia.app.ui.theme.ZhijiaTextButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtpScreen(
    title: String,
    masked: String?,
    code: String,
    secondsLeft: Int,
    loading: Boolean,
    error: String?,
    submitLabel: String,
    onCode: (String) -> Unit,
    onSubmit: () -> Unit,
    onResend: () -> Unit,
    onBack: () -> Unit,
    footer: String? = null,
    showMockOtpHint: Boolean = false,
    showLabOtpHint: Boolean = false,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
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
            Text(
                text = stringResource(R.string.otp_sent, masked.orEmpty()),
                style = MaterialTheme.typography.bodyLarge,
            )
            OutlinedTextField(
                value = code,
                onValueChange = onCode,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.otp_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            if (secondsLeft > 0) {
                Text(
                    text = stringResource(R.string.otp_resend_wait, secondsLeft),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                ZhijiaTextButton(onClick = onResend, enabled = !loading) {
                    Text(stringResource(R.string.otp_resend))
                }
            }
            if (showMockOtpHint) {
                Text(
                    text = stringResource(R.string.otp_mock_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showLabOtpHint) {
                Text(
                    text = stringResource(R.string.otp_lab_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            InlineError(error)
            footer?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LoadingButton(
                label = submitLabel,
                loading = loading,
                enabled = code.length == 6,
                onClick = onSubmit,
            )
        }
    }
}
