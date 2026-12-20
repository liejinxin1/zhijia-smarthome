package com.zhijia.app.ui.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.zhijia.app.ui.theme.CoShellAuthPageBackground
import com.zhijia.app.ui.theme.ZhijiaTextButton
import com.zhijia.app.ui.theme.ZhijiaTheme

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
    Scaffold(containerColor = CoShellAuthPageBackground) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .authFlowPageBackground()
                .padding(padding)
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            AuthFlowTitle(text = title)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.otp_sent, masked.orEmpty()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(24.dp))
            AuthFilledTextField(
                value = code,
                onValueChange = onCode,
                placeholder = { Text(stringResource(R.string.otp_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Spacer(modifier = Modifier.height(8.dp))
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
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.otp_mock_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showLabOtpHint) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.otp_lab_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            InlineError(error)
            footer?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            LoadingButton(
                label = submitLabel,
                loading = loading,
                enabled = code.length == 6,
                onClick = onSubmit,
                modifier = Modifier.padding(bottom = 28.dp),
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 780, widthDp = 360)
@Composable
private fun OtpScreenPreview() {
    ZhijiaTheme {
        OtpScreen(
            title = "输入验证码",
            masked = "138****0000",
            code = "",
            secondsLeft = 42,
            loading = false,
            error = null,
            submitLabel = "验证并登录",
            onCode = {},
            onSubmit = {},
            onResend = {},
            onBack = {},
        )
    }
}