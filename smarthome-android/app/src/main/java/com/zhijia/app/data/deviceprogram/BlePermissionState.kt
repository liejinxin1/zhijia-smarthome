package com.zhijia.app.data.deviceprogram

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/** 蓝牙扫描、连接、广播分别需要的运行时权限说明 */
enum class BlePermissionKind {
    ScanAndConnect,
    Advertise,
}

data class BlePermissionSnapshot(
    val bluetoothEnabled: Boolean,
    val scanGranted: Boolean,
    val connectGranted: Boolean,
    val advertiseGranted: Boolean,
    val legacyLocationGranted: Boolean,
) {
    fun readyForScan(): Boolean =
        bluetoothEnabled && scanGranted && connectGranted &&
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S || legacyLocationGranted)

    fun readyForAdvertise(): Boolean =
        bluetoothEnabled && advertiseGranted && connectGranted

    fun userMessageMissing(kind: BlePermissionKind): String? {
        if (!bluetoothEnabled) return "请先打开手机蓝牙。"
        return when (kind) {
            BlePermissionKind.ScanAndConnect -> when {
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S && !legacyLocationGranted ->
                    "Android 12 以下扫描蓝牙设备需要定位权限，请在系统设置中允许。"
                !scanGranted || !connectGranted -> "需要蓝牙扫描与连接权限才能发现智家设备。"
                else -> null
            }
            BlePermissionKind.Advertise -> when {
                !advertiseGranted -> "需要蓝牙广播权限才能以设备程序模式对外广播。"
                !connectGranted -> "需要蓝牙连接权限才能接受控制端连接。"
                else -> null
            }
        }
    }
}

object BlePermissionHelper {
    fun requiredPermissions(kind: BlePermissionKind): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            when (kind) {
                BlePermissionKind.ScanAndConnect -> arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
                )
                BlePermissionKind.Advertise -> arrayOf(
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                    Manifest.permission.BLUETOOTH_CONNECT,
                )
            }
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
            )
        }

    fun snapshot(context: Context, adapterEnabled: Boolean): BlePermissionSnapshot {
        val pm = context
        fun granted(permission: String): Boolean =
            ContextCompat.checkSelfPermission(pm, permission) == PackageManager.PERMISSION_GRANTED
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            BlePermissionSnapshot(
                bluetoothEnabled = adapterEnabled,
                scanGranted = granted(Manifest.permission.BLUETOOTH_SCAN),
                connectGranted = granted(Manifest.permission.BLUETOOTH_CONNECT),
                advertiseGranted = granted(Manifest.permission.BLUETOOTH_ADVERTISE),
                legacyLocationGranted = true,
            )
        } else {
            BlePermissionSnapshot(
                bluetoothEnabled = adapterEnabled,
                scanGranted = granted(Manifest.permission.BLUETOOTH) &&
                    granted(Manifest.permission.BLUETOOTH_ADMIN),
                connectGranted = granted(Manifest.permission.BLUETOOTH),
                advertiseGranted = granted(Manifest.permission.BLUETOOTH) &&
                    granted(Manifest.permission.BLUETOOTH_ADMIN),
                legacyLocationGranted = granted(Manifest.permission.ACCESS_FINE_LOCATION),
            )
        }
    }
}