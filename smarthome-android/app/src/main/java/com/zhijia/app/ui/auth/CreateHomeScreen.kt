package com.zhijia.app.ui.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.zhijia.app.R
import com.zhijia.app.ui.theme.CoShellAuthPageBackground
import com.zhijia.app.ui.theme.ZhijiaTextButton
import com.zhijia.app.ui.theme.ZhijiaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateHomeScreen(
    accountLabel: String,
    name: String,
    loading: Boolean,
    error: String?,
    onName: (String) -> Unit,
    onCreate: () -> Unit,
    onLogout: () -> Unit,
) {
    Scaffold(containerColor = CoShellAuthPageBackground) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .authFlowPageBackground()
                .padding(padding)
                .padding(horizontal = 24.dp),
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            AuthBrandRow()
            Spacer(modifier = Modifier.height(28.dp))
            AuthFlowTitle(text = stringResource(R.string.create_home_title))
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = accountLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.create_home_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(24.dp))
            AuthFilledTextField(
                value = name,
                onValueChange = onName,
                placeholder = { Text(stringResource(R.string.create_home_label)) },
                supportingText = { Text(stringResource(R.string.create_home_count, name.length)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Spacer(modifier = Modifier.height(12.dp))
            InlineError(error)
            Spacer(modifier = Modifier.weight(1f))
            LoadingButton(
                label = stringResource(R.string.create_home_action),
                loading = loading,
                enabled = name.isNotBlank(),
                onClick = onCreate,
            )
            ZhijiaTextButton(
                onClick = onLogout,
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 28.dp),
            ) {
                Text(stringResource(R.string.create_home_sign_out))
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 780, widthDp = 360)
@Composable
private fun CreateHomeScreenPreview() {
    ZhijiaTheme {
        CreateHomeScreen(
            accountLabel = "138****0000",
            name = "",
            loading = false,
            error = null,
            onName = {},
            onCreate = {},
            onLogout = {},
        )
    }
}