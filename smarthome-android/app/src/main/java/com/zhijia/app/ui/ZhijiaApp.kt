package com.zhijia.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.zhijia.app.R
import com.zhijia.app.data.deviceprogram.AppRole
import com.zhijia.app.data.session.AppPhase
import com.zhijia.app.ui.deviceprogram.DeviceProgramScreen
import com.zhijia.app.di.GraphFactory
import com.zhijia.app.di.LocalAppGraph
import com.zhijia.app.navigation.ZhijiaDestination
import com.zhijia.app.navigation.ZhijiaNavHost
import com.zhijia.app.ui.auth.AuthFlow
import com.zhijia.app.ui.auth.CreateHomeScreen
import com.zhijia.app.ui.auth.CreateHomeViewModel
import com.zhijia.app.ui.auth.LoadingButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun ZhijiaApp() {
    val graph = LocalAppGraph.current
    val appRole by graph.appRole.collectAsState()
  if (appRole == AppRole.DeviceProgram) {
        DeviceProgramScreen()
        return
    }
    val phase by graph.session.phase.collectAsState()
    when (val current = phase) {
        AppPhase.Booting -> Booting()
        AppPhase.SignedOut -> AuthFlow()
        is AppPhase.NeedsHome -> CreateHomeGate(accountLabel = current.accountLabel)
        is AppPhase.InHome -> MainShell(
            homeName = current.homeName,
            accountLabel = current.accountLabel,
            session = graph.session,
            labMode = graph.usesLocalFakeCloud,
        )
        is AppPhase.HomeUnavailable -> HomeUnavailable(message = current.message)
    }
}

@Composable
private fun Booting() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator()
            Text(stringResource(R.string.booting), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HomeUnavailable(message: String) {
    val graph = LocalAppGraph.current
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge)
        LoadingButton(
            label = stringResource(R.string.home_retry),
            loading = false,
            enabled = true,
            onClick = { scope.launch { graph.session.retryHomes() } },
        )
    }
}

@Composable
private fun CreateHomeGate(accountLabel: String) {
    val graph = LocalAppGraph.current
    val viewModel: CreateHomeViewModel = viewModel(
        key = accountLabel,
        factory = GraphFactory {
            CreateHomeViewModel(
                com.zhijia.app.data.auth.CreateHomeRepository(graph.session),
                graph.messages,
            )
        },
    )
    CreateHomeScreen(
        accountLabel = accountLabel,
        name = viewModel.name,
        loading = viewModel.loading,
        error = viewModel.error,
        onName = viewModel::onName,
        onCreate = viewModel::create,
        onLogout = viewModel::logout,
    )
}

@Composable
private fun MainShell(
    homeName: String,
    accountLabel: String,
    session: com.zhijia.app.data.session.AuthSession,
    labMode: Boolean,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    LaunchedEffect(labMode) {
        if (!labMode) return@LaunchedEffect
        while (isActive) {
            delay(15_000)
            session.validateSessionActive()
        }
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }
    val showBar = currentRoute in ZhijiaDestination.entries.map { it.route }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    ZhijiaDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        ZhijiaNavHost(
            navController = navController,
            snackbarHostState = snackbarHostState,
            homeName = homeName,
            accountLabel = accountLabel,
            modifier = Modifier.padding(innerPadding),
        )
    }
}
