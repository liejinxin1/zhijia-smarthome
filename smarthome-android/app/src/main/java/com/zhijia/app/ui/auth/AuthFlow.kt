package com.zhijia.app.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.zhijia.app.BuildConfig
import com.zhijia.app.R
import com.zhijia.app.di.GraphFactory
import com.zhijia.app.di.LocalAppGraph
import androidx.compose.ui.res.stringResource
import com.zhijia.app.ui.settings.rememberDebugBackendUiState

@Composable
fun AuthFlow() {
    val graph = LocalAppGraph.current
    val viewModel: AuthViewModel = viewModel(
        factory = GraphFactory {
            AuthViewModel(
                com.zhijia.app.data.auth.AuthRepository(graph.session),
                graph.messages,
            )
        },
    )
    val navController = rememberNavController()
    val debugBackend = rememberDebugBackendUiState(graph)
    val channel by viewModel.channel
    val destination by viewModel.destination
    val code by viewModel.code
    val masked by viewModel.masked
    val secondsLeft by viewModel.secondsLeft
    val loading by viewModel.loading
    val error by viewModel.error

    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            if (event is AuthEvent.CodeSent) {
                navController.navigate("otp")
            }
        }
    }

    NavHost(navController = navController, startDestination = "welcome") {
        composable("welcome") {
            WelcomeScreen(
                onStart = { navController.navigate("identifier") },
                onOpenDebugLab = if (BuildConfig.DEBUG) {
                    { navController.navigate("debug_lab") }
                } else {
                    null
                },
            )
        }
        composable("identifier") {
            IdentifierScreen(
                channel = channel,
                destination = destination,
                loading = loading,
                error = error,
                onChannel = viewModel::onChannel,
                onDestination = viewModel::onDestination,
                onSend = viewModel::sendCode,
                onBack = { navController.popBackStack() },
                showLabHostStrip = BuildConfig.DEBUG && debugBackend.showLabStripOnAuth,
                labHost = debugBackend.labHost,
                onLabHost = debugBackend.onLabHost,
                apiBasePreview = debugBackend.apiBasePreview,
                backendApplied = debugBackend.backendApplied,
                onOpenFullDebug = if (BuildConfig.DEBUG) {
                    { navController.navigate("debug_lab") }
                } else {
                    null
                },
                onFlushPendingLabFields = debugBackend.flushPendingLabFieldChanges,
            )
        }
        composable("debug_lab") {
            DebugLabSettingsScreen(
                debugBackend = debugBackend,
                onBack = { navController.popBackStack() },
                onEnterDeviceProgram = {},
            )
        }
        composable("otp") {
            OtpScreen(
                title = stringResource(R.string.otp_title),
                masked = masked,
                code = code,
                secondsLeft = secondsLeft,
                loading = loading,
                error = error,
                submitLabel = stringResource(R.string.otp_submit),
                onCode = viewModel::onCode,
                onSubmit = viewModel::verify,
                onResend = viewModel::sendCode,
                onBack = { navController.popBackStack() },
                showMockOtpHint = false,
                showLabOtpHint = graph.debugBackend.usesLocalFakeCloud(),
            )
        }
    }
}
