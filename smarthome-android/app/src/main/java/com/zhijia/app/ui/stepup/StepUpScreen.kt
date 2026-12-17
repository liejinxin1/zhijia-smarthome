package com.zhijia.app.ui.stepup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.ui.auth.LoadingButton
import com.zhijia.app.ui.auth.OtpScreen

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun StepUpScreen(
    title: String,
    masked: String?,
    code: String,
    secondsLeft: Int,
    loading: Boolean,
    error: String?,
    missingDestination: Boolean,
    unboundMessage: String?,
    onCode: (String) -> Unit,
    onSubmit: () -> Unit,
    onResend: () -> Unit,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    if (unboundMessage != null) {
        Scaffold(
            topBar = {
                androidx.compose.material3.TopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        androidx.compose.material3.IconButton(onClick = onDone) {
                            androidx.compose.material3.Icon(
                                androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    },
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(unboundMessage, style = MaterialTheme.typography.bodyLarge)
                LoadingButton(
                    label = stringResource(R.string.step_up_done_action),
                    loading = false,
                    enabled = true,
                    onClick = onDone,
                )
            }
        }
        return
    }
    OtpScreen(
        title = title,
        masked = masked,
        code = code,
        secondsLeft = secondsLeft,
        loading = loading,
        error = if (missingDestination) stringResource(R.string.step_up_missing_destination) else error,
        submitLabel = stringResource(R.string.step_up_submit),
        onCode = onCode,
        onSubmit = onSubmit,
        onResend = onResend,
        onBack = onBack,
        showLabOtpHint = true,
        showMockOtpHint = true,
    )
}
