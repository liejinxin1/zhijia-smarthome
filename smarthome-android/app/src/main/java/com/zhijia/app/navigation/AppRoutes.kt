package com.zhijia.app.navigation

import android.net.Uri

object AppRoutes {
    const val ACCOUNT = "account"
    const val UNBIND = "unbind"
    const val STEP_UP = "step_up/{purpose}?deviceId={deviceId}&deviceName={deviceName}"
    const val ROOM_DETAIL = "room/{roomName}"

    fun roomDetail(roomName: String): String = "room/${Uri.encode(roomName)}"

    fun stepUp(purpose: String, deviceId: String = "", deviceName: String = ""): String {
        return "step_up/$purpose?deviceId=${Uri.encode(deviceId)}&deviceName=${Uri.encode(deviceName)}"
    }
}
