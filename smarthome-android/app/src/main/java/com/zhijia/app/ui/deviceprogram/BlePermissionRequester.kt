package com.zhijia.app.ui.deviceprogram

import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.isActive
import com.zhijia.app.data.deviceprogram.BlePermissionHelper
import com.zhijia.app.data.deviceprogram.BlePermissionKind

/**
 * 在 Compose 里一次性申请蓝牙相关运行时权限。
 */
@Composable
fun rememberBlePermissionLauncher(
    kind: BlePermissionKind,
    onResult: (granted: Boolean) -> Unit,
): () -> Unit {
    val contract = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val allGranted = result.values.all { it }
        onResult(allGranted)
    }
    return {
        contract.launch(BlePermissionHelper.requiredPermissions(kind))
    }
}

@Composable
fun RequestBlePermissionsOnLaunch(
    kind: BlePermissionKind,
    trigger: Boolean,
    onReady: () -> Unit,
    onDenied: (String?) -> Unit,
) {
    val context = LocalContext.current
    var requested by remember { mutableStateOf(false) }
    val request = rememberBlePermissionLauncher(kind) { granted ->
        val snap = BlePermissionHelper.snapshot(
            context,
            android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.isEnabled == true,
        )
        if (granted && when (kind) {
                BlePermissionKind.ScanAndConnect -> snap.readyForScan()
                BlePermissionKind.Advertise -> snap.readyForAdvertise()
            }
        ) {
            onReady()
        } else {
            onDenied(snap.userMessageMissing(kind))
        }
    }
    LaunchedEffect(trigger) {
        if (!trigger || requested) return@LaunchedEffect
        requested = true
        val adapterOn = android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.isEnabled == true
        val snap = BlePermissionHelper.snapshot(context, adapterOn)
        val ready = when (kind) {
            BlePermissionKind.ScanAndConnect -> snap.readyForScan()
            BlePermissionKind.Advertise -> snap.readyForAdvertise()
        }
        if (ready) {
            onReady()
            return@LaunchedEffect
        }
        // 蓝牙未开或权限不足：先给出明确文案；仅缺权限时再弹系统授权框
        val missingMsg = snap.userMessageMissing(kind)
        if (!snap.bluetoothEnabled) {
            onDenied(missingMsg)
            return@LaunchedEffect
        }
        val perms = BlePermissionHelper.requiredPermissions(kind)
        val needRequest = perms.any {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (needRequest) {
            request()
        } else {
            onDenied(missingMsg)
        }
    }
}

/**
 * 页面回到前台或用户后来打开蓝牙时重新检测，避免首进时蓝牙关闭后「开始广播」永远无响应。
 */
@Composable
fun RecheckBleReadinessOnResume(
    kind: BlePermissionKind,
    onReady: () -> Unit,
    onBlocked: (String?) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(kind, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                val adapterOn = android.bluetooth.BluetoothAdapter.getDefaultAdapter()?.isEnabled == true
                val snap = BlePermissionHelper.snapshot(context, adapterOn)
                val ready = when (kind) {
                    BlePermissionKind.ScanAndConnect -> snap.readyForScan()
                    BlePermissionKind.Advertise -> snap.readyForAdvertise()
                }
                if (ready) {
                    onReady()
                } else {
                    onBlocked(snap.userMessageMissing(kind))
                }
                kotlinx.coroutines.delay(1_000)
            }
        }
    }
}