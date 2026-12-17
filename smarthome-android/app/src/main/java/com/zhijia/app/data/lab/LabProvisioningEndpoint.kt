package com.zhijia.app.data.lab

import android.os.Build

/**
 * 设备程序蓝牙配网下发 MQTT 地址时的宿主机/端口解析。
 * 真机禁止在未配置时静默使用模拟器专用地址 10.0.2.2。
 */
object LabProvisioningEndpoint {
    sealed interface Resolution {
        data class Ready(val mqttHost: String, val mqttPort: Int) : Resolution
        data class NeedUserConfig(val message: String) : Resolution
    }

    fun resolveForDeviceProgramProvisioning(debugBackend: DebugBackendPreferences): Resolution {
        val mqttPort = debugBackend.getMqttPort()
        val emulator = isProbablyEmulator()
        val explicitHost = debugBackend.readStoredLabHostOrNull()

        val host = when {
            explicitHost != null -> explicitHost
            emulator -> LabEndpoints.EMULATOR_HOST
            else -> return Resolution.NeedUserConfig(
                "真机设备程序连云前，请在控制端手机的 设置 → App 接实验室 填写「实验室宿主机」为电脑的局域网 IP（例如 192.168.x.x），" +
                    "MQTT 端口与 smarthome-cloud 映射一致（默认真云 **1884**）；10.0.2.2 仅适用于官方 Android 模拟器。",
            )
        }

        if (!emulator && host == LabEndpoints.EMULATOR_HOST) {
            return Resolution.NeedUserConfig(
                "真机不能使用 10.0.2.2。请在 设置 → App 接实验室 改为电脑局域网 IP。",
            )
        }

        if (!emulator && isLoopbackHost(host)) {
            return Resolution.NeedUserConfig(
                "真机不能使用 127.0.0.1 或 localhost（会指向手机本机）。请在 设置 → App 接实验室 填写电脑的局域网 IP（如 192.168.x.x）。" +
                    "雷电等模拟器经 adb reverse 时仍可使用 127.0.0.1。",
            )
        }

        return Resolution.Ready(host, mqttPort)
    }

    internal fun isLoopbackHost(host: String): Boolean {
        val normalized = host.trim().lowercase()
        return normalized == "127.0.0.1" ||
            normalized == "localhost" ||
            normalized == "::1" ||
            normalized.startsWith("127.")
    }

    fun isProbablyEmulator(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        if (fingerprint.startsWith("generic") || fingerprint.contains("emulator")) return true
        val model = Build.MODEL.lowercase()
        if (model.contains("android sdk built for x86") || model.contains("emulator")) return true
        val product = Build.PRODUCT.lowercase()
        if (product.contains("sdk") || product.contains("emulator")) return true
        val brand = Build.BRAND.lowercase()
        val device = Build.DEVICE.lowercase()
        if (brand.startsWith("generic") && device.startsWith("generic")) return true
        val hardware = Build.HARDWARE.lowercase()
        if (
            hardware.contains("goldfish") ||
            hardware.contains("ranchu") ||
            hardware.contains("vbox") ||
            hardware.contains("nox") ||
            hardware.contains("ld")
        ) {
            return true
        }
        val manufacturer = Build.MANUFACTURER.lowercase()
        if (manufacturer.contains("leidian") || manufacturer.contains("ldplayer")) return true
        if (product.contains("ld") || product.contains("leidian")) return true
        if (model.contains("ldplayer") || model.contains("leidian")) return true
        return false
    }
}