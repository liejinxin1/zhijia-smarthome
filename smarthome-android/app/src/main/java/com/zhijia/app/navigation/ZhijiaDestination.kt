package com.zhijia.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.zhijia.app.R

enum class ZhijiaDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Home("home", R.string.tab_home, Icons.Filled.Home),
    Rooms("rooms", R.string.tab_rooms, Icons.Filled.MeetingRoom),
    Profile("profile", R.string.tab_profile, Icons.Filled.Person),
}