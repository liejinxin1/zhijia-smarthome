package com.zhijia.app.ui.rooms

import com.zhijia.app.R
import java.lang.Math.floorMod

/**
 * 房间名 → 照片资源。同一房间名始终映射同一张图（使用 [String.hashCode]，
 * JVM 上对相同字符串稳定，重启后不变）。
 */
object RoomPhotoResources {
    private val livingRoomPhotos = intArrayOf(
        R.drawable.img_room_living_fireplace,
        R.drawable.img_room_lounge_yellow_chair,
        R.drawable.img_room_living_dark_sofa,
        R.drawable.img_room_living_evening,
    )

    private val allPhotos = intArrayOf(
        R.drawable.img_room_living_fireplace,
        R.drawable.img_room_lounge_yellow_chair,
        R.drawable.img_room_living_dark_sofa,
        R.drawable.img_room_bedroom,
        R.drawable.img_room_living_evening,
        R.drawable.img_room_study,
    )

    fun photoResId(roomName: String): Int {
        val normalized = roomName.trim().lowercase()
        if (normalized.isEmpty()) {
            return allPhotos[0]
        }
        return when {
            isBedroomName(normalized) -> R.drawable.img_room_bedroom
            isStudyName(normalized) -> R.drawable.img_room_study
            isLivingRoomName(normalized) -> {
                livingRoomPhotos[floorMod(normalized.hashCode(), livingRoomPhotos.size)]
            }
            else -> allPhotos[floorMod(normalized.hashCode(), allPhotos.size)]
        }
    }

    private fun isBedroomName(name: String): Boolean =
        name.contains("卧室") ||
            name.contains("主卧") ||
            name.contains("次卧") ||
            name.contains("bedroom")

    private fun isStudyName(name: String): Boolean =
        name.contains("书房") ||
            name.contains("办公") ||
            name.contains("study") ||
            name.contains("office")

    private fun isLivingRoomName(name: String): Boolean =
        name.contains("客厅") ||
            name.contains("起居室") ||
            name.contains("living") ||
            name.contains("客廳")
}