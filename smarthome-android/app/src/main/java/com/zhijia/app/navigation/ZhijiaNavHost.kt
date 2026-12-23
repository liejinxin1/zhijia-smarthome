package com.zhijia.app.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.zhijia.app.ui.settings.DebugBackendUiState
import androidx.navigation.navArgument
import android.net.Uri
import com.zhijia.app.R
import com.zhijia.app.data.deviceprogram.BlePermissionKind
import com.zhijia.app.ui.ble.BleCloudProvisionScreen
import com.zhijia.app.ui.deviceprogram.RequestBlePermissionsOnLaunch
import com.zhijia.app.data.api.model.CloudDevice
import com.zhijia.app.data.api.model.OtpPurpose
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.zhijia.app.di.AppGraph
import com.zhijia.app.di.GraphFactory
import com.zhijia.app.di.LocalAppGraph
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import com.zhijia.app.ui.commission.AddDeviceBottomSheet
import com.zhijia.app.ui.commission.CommissioningViewModel
import com.zhijia.app.ui.commission.DeviceDetailScreen
import com.zhijia.app.ui.commission.DeviceDetailViewModel
import com.zhijia.app.ui.home.HomeDevicesViewModel
import com.zhijia.app.ui.home.HomeScenesViewModel
import com.zhijia.app.ui.home.HomeScreen
import com.zhijia.app.ui.scene.AddSceneBottomSheet
import com.zhijia.app.ui.profile.ProfileScreen
import com.zhijia.app.ui.rooms.AddRoomBottomSheet
import com.zhijia.app.ui.rooms.RoomDetailScreen
import com.zhijia.app.ui.rooms.RoomPhotoResources
import com.zhijia.app.ui.rooms.RoomsScreen
import com.zhijia.app.ui.rooms.RoomsViewModel
import com.zhijia.app.ui.rooms.buildDeviceTypeSummaries
import com.zhijia.app.ui.rooms.buildRoomGroups
import com.zhijia.app.ui.rooms.cloudDeviceTypeIcon
import com.zhijia.app.ui.rooms.devicesInRoom
import com.zhijia.app.ui.rooms.isRoomListed
import com.zhijia.app.ui.settings.AccountSecurityScreen
import com.zhijia.app.ui.settings.AccountViewModel
import com.zhijia.app.ui.stepup.StepUpScreen
import com.zhijia.app.ui.stepup.StepUpViewModel
import com.zhijia.app.ui.stepup.UnbindDeviceScreen

@Composable
fun ZhijiaNavHost(
    navController: NavHostController,
    snackbarHostState: SnackbarHostState,
    homeName: String,
    accountLabel: String,
    debugBackendUi: DebugBackendUiState,
    modifier: Modifier = Modifier,
) {
    val graph = LocalAppGraph.current
    NavHost(
        navController = navController,
        startDestination = ZhijiaDestination.Home.route,
        modifier = modifier,
        enterTransition = { bottomTabEnterTransition(initialState, targetState) },
        exitTransition = { bottomTabExitTransition(initialState, targetState) },
        popEnterTransition = { bottomTabEnterTransition(initialState, targetState) },
        popExitTransition = { bottomTabExitTransition(initialState, targetState) },
    ) {
        composable(ZhijiaDestination.Home.route) {
            val devicesViewModel: HomeDevicesViewModel = viewModel(
                factory = homeDevicesFactory(graph),
            )
            val lifecycleOwner = LocalLifecycleOwner.current
            LaunchedEffect(lifecycleOwner) {
                lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    devicesViewModel.refresh()
                    kotlinx.coroutines.awaitCancellation()
                }
            }
            LaunchedEffect(graph) {
                graph.backendGeneration.collectLatest {
                    devicesViewModel.onBackendRebuilt()
                }
            }
            val commissioningViewModel: CommissioningViewModel = viewModel(
                key = "commissioning",
                factory = commissioningFactory(graph),
            )
            val roomsViewModel: RoomsViewModel = viewModel(
                key = "rooms_vm_home",
                factory = roomsViewModelFactory(graph),
            )
            LaunchedEffect(Unit) { roomsViewModel.reload() }
            val homeScenesViewModel: HomeScenesViewModel = viewModel(
                key = "home_scenes",
                factory = homeScenesFactory(graph),
            )
            LaunchedEffect(lifecycleOwner) {
                lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    homeScenesViewModel.reload()
                    kotlinx.coroutines.awaitCancellation()
                }
            }
            var showAddDeviceSheet by remember { mutableStateOf(false) }
            var showAddSceneSheet by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            val sceneExecuteFailedTemplate = stringResource(R.string.scene_execute_failed)
            var blePermissionsReady by remember { mutableStateOf(false) }
            LaunchedEffect(showAddDeviceSheet) {
                if (!showAddDeviceSheet) return@LaunchedEffect
                if (graph.usesLocalFakeCloud) {
                    commissioningViewModel.refreshDiscoverableList()
                }
                commissioningViewModel.refreshBleDirectScan()
            }
            RequestBlePermissionsOnLaunch(
                kind = BlePermissionKind.ScanAndConnect,
                trigger = showAddDeviceSheet,
                onReady = {
                    blePermissionsReady = true
                    if (showAddDeviceSheet) {
                        commissioningViewModel.refreshBleDirectScan()
                    }
                },
                onDenied = { msg ->
                    commissioningViewModel.bleScanHint = msg ?: "未授予蓝牙扫描权限，仍可走模拟配网。"
                },
            )
            LaunchedEffect(showAddDeviceSheet, blePermissionsReady) {
                if (!showAddDeviceSheet || !blePermissionsReady) return@LaunchedEffect
                while (isActive) {
                    commissioningViewModel.pollBleDirectScan()
                    delay(1_500)
                }
            }
            val mqttAlert = if (devicesViewModel.showMqttDisconnectedBanner()) {
                stringResource(R.string.mqtt_disconnected_banner)
            } else {
                null
            }
            val commissionRoomChoices = buildRoomGroups(
                devices = devicesViewModel.devices,
                room = devicesViewModel::room,
                poweredOn = { false },
                deviceIcon = ::cloudDeviceTypeIcon,
                userCreatedRooms = roomsViewModel.userCreatedRooms,
            ).map { it.roomName }
            HomeScreen(
                homeName = homeName,
                cloudDevices = devicesViewModel.devices,
                cloudTitle = devicesViewModel::title,
                cloudRoom = devicesViewModel::room,
                cloudDeviceOnline = devicesViewModel::deviceOnline,
                cloudPowerOn = devicesViewModel::powerOn,
                cloudCanTogglePower = devicesViewModel::canTogglePower,
                onCloudPowerChange = devicesViewModel::setPower,
                mqttAlert = mqttAlert,
                labMode = graph.usesLocalFakeCloud,
                onAddDevice = { showAddDeviceSheet = true },
                sceneItems = homeScenesViewModel.uiItems(),
                onAddScene = { showAddSceneSheet = true },
                onActivateScene = { record ->
                    devicesViewModel.executeSceneActions(record.deviceActions) { failed ->
                        scope.launch {
                            if (failed.isNotEmpty()) {
                                snackbarHostState.showSnackbar(
                                    sceneExecuteFailedTemplate.format(failed.joinToString("、")),
                                )
                            }
                        }
                    }
                },
                onOpenDevice = { navController.navigate("device/$it") },
                snackbarHostState = snackbarHostState,
            )
            if (showAddSceneSheet) {
                AddSceneBottomSheet(
                    devices = devicesViewModel.devices,
                    deviceTitle = devicesViewModel::title,
                    deviceRoom = devicesViewModel::room,
                    roomFilterNames = commissionRoomChoices,
                    devicePowerOn = devicesViewModel::powerOn,
                    onSave = homeScenesViewModel::addScene,
                    onDismiss = { showAddSceneSheet = false },
                )
            }
            if (showAddDeviceSheet) {
                AddDeviceBottomSheet(
                    viewModel = commissioningViewModel,
                    availableRooms = commissionRoomChoices,
                    onOpenDevice = { deviceId ->
                        showAddDeviceSheet = false
                        navController.navigate("device/$deviceId")
                    },
                    onFinished = { devicesViewModel.refresh() },
                    onDismiss = { showAddDeviceSheet = false },
                )
            }
        }
        composable(ZhijiaDestination.Rooms.route) {
            val devicesViewModel: HomeDevicesViewModel = viewModel(
                key = "home_devices",
                factory = homeDevicesFactory(graph),
            )
            val roomsViewModel: RoomsViewModel = viewModel(
                key = "rooms_vm",
                factory = roomsViewModelFactory(graph),
            )
            val lifecycleOwner = LocalLifecycleOwner.current
            LaunchedEffect(lifecycleOwner) {
                lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    devicesViewModel.refresh()
                    roomsViewModel.reload()
                    kotlinx.coroutines.awaitCancellation()
                }
            }
            val allDevices = devicesViewModel.devices
            val roomGroups = buildRoomGroups(
                devices = allDevices,
                room = devicesViewModel::room,
                poweredOn = devicesViewModel::powerOn,
                deviceIcon = ::cloudDeviceTypeIcon,
                userCreatedRooms = roomsViewModel.userCreatedRooms,
            )
            var showAddRoomSheet by remember { mutableStateOf(false) }
            RoomsScreen(
                groups = roomGroups,
                typeSummaries = buildDeviceTypeSummaries(allDevices, ::cloudDeviceTypeIcon),
                onOpenRoom = { name -> navController.navigate(AppRoutes.roomDetail(name)) },
                onAddRoom = { showAddRoomSheet = true },
            )
            if (showAddRoomSheet) {
                val existingNames = roomsViewModel.visibleRoomNames(allDevices, devicesViewModel::room)
                AddRoomBottomSheet(
                    devices = allDevices,
                    deviceTitle = devicesViewModel::title,
                    existingRoomNames = existingNames,
                    onComplete = { name, photoAsset, deviceIds ->
                        roomsViewModel.addUserRoom(
                            roomName = name,
                            photoAsset = photoAsset,
                            selectedDeviceIds = deviceIds,
                            devices = allDevices,
                            displayExistingNames = existingNames,
                            deviceTitle = devicesViewModel::title,
                        )
                    },
                    onDismiss = { showAddRoomSheet = false },
                )
            }
        }
        composable(
            route = AppRoutes.ROOM_DETAIL,
            arguments = listOf(navArgument("roomName") { type = NavType.StringType }),
        ) { entry ->
            val roomName = Uri.decode(entry.arguments?.getString("roomName").orEmpty())
            val devicesViewModel: HomeDevicesViewModel = viewModel(
                key = "home_devices",
                factory = homeDevicesFactory(graph),
            )
            val lifecycleOwner = LocalLifecycleOwner.current
            LaunchedEffect(lifecycleOwner) {
                lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    devicesViewModel.refresh()
                    kotlinx.coroutines.awaitCancellation()
                }
            }
            val roomsViewModel: RoomsViewModel = viewModel(
                key = "rooms_vm",
                factory = roomsViewModelFactory(graph),
            )
            LaunchedEffect(Unit) { roomsViewModel.reload() }
            val roomGroups = buildRoomGroups(
                devices = devicesViewModel.devices,
                room = devicesViewModel::room,
                poweredOn = devicesViewModel::powerOn,
                deviceIcon = ::cloudDeviceTypeIcon,
                userCreatedRooms = roomsViewModel.userCreatedRooms,
            )
            val roomDevices = devicesInRoom(
                devices = devicesViewModel.devices,
                roomName = roomName,
                room = devicesViewModel::room,
            )
            val photoResId = roomGroups.firstOrNull { it.roomName == roomName }?.photoResId
                ?: RoomPhotoResources.photoResId(roomName)
            RoomDetailScreen(
                roomName = roomName,
                photoResId = photoResId,
                devices = roomDevices,
                roomListed = isRoomListed(roomName, roomGroups),
                title = devicesViewModel::title,
                deviceOnline = devicesViewModel::deviceOnline,
                powerOn = devicesViewModel::powerOn,
                canTogglePower = devicesViewModel::canTogglePower,
                onPowerChange = devicesViewModel::setPower,
                onOpenDevice = { id -> navController.navigate("device/$id") },
                onBack = { navController.popBackStack() },
            )
        }
        composable(ZhijiaDestination.Profile.route) {
            ProfileScreen(
                homeName = homeName,
                accountLabel = accountLabel,
                debugBackend = debugBackendUi,
                onOpenAccount = { navController.navigate(AppRoutes.ACCOUNT) },
            )
        }
        composable(AppRoutes.ACCOUNT) {
            val viewModel: AccountViewModel = viewModel(
                factory = GraphFactory {
                    AccountViewModel(
                        com.zhijia.app.data.settings.AccountRepository(graph.session),
                        graph.messages,
                    )
                },
            )
            val kicked = stringResource(R.string.account_kicked)
            LaunchedEffect(viewModel) {
                viewModel.eventFlow.collect {
                    snackbarHostState.showSnackbar(kicked)
                }
            }
            AccountSecurityScreen(
                accountLabel = accountLabel,
                homeName = homeName,
                sessions = viewModel.sessions,
                loading = viewModel.loading,
                error = viewModel.error,
                onBack = { navController.popBackStack() },
                onRefresh = viewModel::refresh,
                onKick = { viewModel.kick(it.id) },
                onLogout = viewModel::logout,
                onUnbind = { navController.navigate(AppRoutes.UNBIND) },
                onDeleteHome = { navController.navigate(AppRoutes.stepUp(OtpPurpose.DELETE_HOME)) },
            )
        }
        composable(
            route = "ble_cloud_provision/{address}/{name}/{typeWire}",
            arguments = listOf(
                navArgument("address") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType },
                navArgument("typeWire") {
                    type = NavType.StringType
                    defaultValue = "_"
                },
            ),
        ) { entry ->
            val address = Uri.decode(entry.arguments?.getString("address").orEmpty())
            val name = Uri.decode(entry.arguments?.getString("name").orEmpty())
            val typeWire = entry.arguments?.getString("typeWire").orEmpty()
            BleCloudProvisionScreen(
                address = address,
                name = name,
                typeWire = typeWire,
                onOpenDevice = { deviceId -> navController.navigate("device/$deviceId") },
                onBack = { navController.popBackStack() },
            )
        }
        composable("device/{deviceId}") { entry ->
            val deviceId = entry.arguments?.getString("deviceId").orEmpty()
            val viewModel: DeviceDetailViewModel = viewModel(
                key = deviceId,
                factory = GraphFactory {
                    DeviceDetailViewModel(
                        repository = com.zhijia.app.data.commission.DeviceDetailRepository(
                            graph.session,
                            { graph.commissioning },
                            graph.mqttHub,
                        ),
                        commissioning = { graph.commissioning },
                        session = graph.session,
                        presentation = graph.presentation,
                        messages = graph.messages,
                        mqttHub = graph.mqttHub,
                        labMode = { graph.usesLocalFakeCloud },
                        deviceId = deviceId,
                    )
                },
            )
            DeviceDetailScreen(
                controlLayout = viewModel.controlLayout(),
                detail = viewModel.detail,
                localName = viewModel.localName(),
                localRoom = viewModel.localRoom(),
                shadow = viewModel.shadow(),
                mqttStateLine = viewModel.mqttStateLine,
                mqttEventLine = viewModel.lastMqttEventLine,
                showCloudDependentBanner = viewModel.showCloudDependentBanner(),
                showGatewayBanner = viewModel.showGatewayBanner(),
                lockUnlocked = viewModel.lockIsUnlocked(),
                lightOn = viewModel.lightIsOn(),
                brightnessPercent = viewModel.brightnessPercent(),
                targetTemperature = viewModel.targetTemperature(),
                acPowerOn = viewModel.acPowerOn(),
                commandMessage = viewModel.commandMessage,
                accessSample = viewModel.accessSample,
                error = viewModel.error,
                loading = viewModel.loading,
                thingSpec = viewModel.thingSpec,
                liveValues = viewModel.liveValues,
                onPropertyChange = viewModel::setProperty,
                onActionTrigger = viewModel::triggerAction,
                onRefresh = viewModel::refresh,
                onFailNext = viewModel::failNextProbe,
                onToggleLock = viewModel::toggleLock,
                onLightOn = { viewModel.setLight(true) },
                onLightOff = { viewModel.setLight(false) },
                onUnbind = {
                    navController.navigate(AppRoutes.stepUp(OtpPurpose.UNBIND_DEVICE, deviceId, viewModel.localName().orEmpty()))
                },
                onTransfer = {
                    navController.navigate(AppRoutes.stepUp(OtpPurpose.TRANSFER_DEVICE, deviceId, viewModel.localName().orEmpty()))
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable(AppRoutes.UNBIND) {
            UnbindDeviceScreen(
                onBack = { navController.popBackStack() },
                onPick = { deviceId, displayName ->
                    navController.navigate(
                        AppRoutes.stepUp(OtpPurpose.UNBIND_DEVICE, deviceId, displayName),
                    )
                },
            )
        }
        composable(
            route = AppRoutes.STEP_UP,
            arguments = listOf(
                navArgument("purpose") { type = NavType.StringType },
                navArgument("deviceId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("deviceName") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            val purpose = entry.arguments?.getString("purpose").orEmpty()
            val deviceName = entry.arguments?.getString("deviceName").orEmpty()
            val viewModel: StepUpViewModel = viewModel(
                key = "$purpose/$deviceName",
                factory = GraphFactory {
                    StepUpViewModel(
                        graph.session,
                        graph.messages,
                        com.zhijia.app.data.stepup.StepUpRepository(
                            graph.session,
                            { graph.commissioning },
                            graph.presentation,
                            graph.deviceCacheStore,
                        ),
                        purpose,
                        deviceName,
                        entry.arguments?.getString("deviceId").orEmpty(),
                    )
                },
            )
            val deleted = stringResource(R.string.home_deleted)
            LaunchedEffect(viewModel) {
                viewModel.eventFlow.collect { event ->
                    if (event is com.zhijia.app.ui.stepup.StepUpEvent.HomeDeleted) {
                        snackbarHostState.showSnackbar(deleted)
                        navController.popBackStack(AppRoutes.ACCOUNT, inclusive = false)
                    }
                }
            }
            val title = when (purpose) {
                OtpPurpose.DELETE_HOME -> stringResource(R.string.step_up_delete_title)
                else -> stringResource(R.string.step_up_unbind_title)
            }
            StepUpScreen(
                title = title,
                masked = viewModel.masked,
                code = viewModel.code,
                secondsLeft = viewModel.secondsLeft,
                loading = viewModel.loading,
                error = viewModel.error,
                missingDestination = viewModel.missingDestination,
                unboundMessage = when {
                    viewModel.unbound -> stringResource(R.string.step_up_unbind_done, deviceName)
                    viewModel.transferToken != null -> stringResource(R.string.transfer_ready) +
                        "\n" + viewModel.transferToken +
                        "\n" + stringResource(R.string.transfer_expires, viewModel.transferExpires.orEmpty())
                    else -> null
                },
                onCode = viewModel::onCode,
                onSubmit = viewModel::verify,
                onResend = viewModel::send,
                onBack = {
                    if (viewModel.unbound) {
                        val popped = navController.popBackStack(AppRoutes.ACCOUNT, inclusive = false)
                        if (!popped) {
                            navController.popBackStack(ZhijiaDestination.Home.route, inclusive = false)
                        }
                    } else {
                        navController.popBackStack()
                    }
                },
                onDone = {
                    val popped = navController.popBackStack(AppRoutes.ACCOUNT, inclusive = false)
                    if (!popped) {
                        navController.popBackStack(ZhijiaDestination.Home.route, inclusive = false)
                    }
                },
            )
        }
    }
}

private fun homeScenesFactory(graph: AppGraph) = GraphFactory {
    HomeScenesViewModel(
        session = graph.session,
        sceneStore = graph.homeSceneStore,
    )
}

private fun roomsViewModelFactory(graph: AppGraph) = GraphFactory {
    RoomsViewModel(
        session = graph.session,
        userCreatedRoomsStore = graph.userCreatedRoomsStore,
        presentation = graph.presentation,
    )
}

private fun homeDevicesFactory(graph: AppGraph) = GraphFactory {
    HomeDevicesViewModel(
        repository = com.zhijia.app.data.home.HomeDevicesRepository(
            graph.session,
            { graph.commissioning },
            graph.presentation,
        ),
        session = graph.session,
        mqttHub = graph.mqttHub,
        presentation = graph.presentation,
        labMode = { graph.usesLocalFakeCloud },
        deviceCache = graph.deviceCacheStore,
    )
}

private fun commissioningFactory(graph: AppGraph) = GraphFactory {
    CommissioningViewModel(
        repository = com.zhijia.app.data.commission.CommissioningRepository(
            session = graph.session,
            commissioning = { graph.commissioning },
            commissioner = graph.commissioner,
            labDiscoverableStore = graph.labDiscoverableStore,
            labBehaviorClient = graph.labBehaviorClient,
            bleDirectRepository = graph.bleDirectRepository,
            apiBaseUrl = graph::currentApiBaseUrl,
            labMode = { graph.usesLocalFakeCloud },
        ),
        session = graph.session,
        commissioning = { graph.commissioning },
        commissioner = graph.commissioner,
        presentation = graph.presentation,
        messages = graph.messages,
        simulatorEnabled = graph.simulator::isEnabled,
        labMode = { graph.usesLocalFakeCloud },
        apiBaseUrl = graph::currentApiBaseUrl,
        roomStore = graph.roomStore,
        bleDirectRepository = graph.bleDirectRepository,
    )
}
