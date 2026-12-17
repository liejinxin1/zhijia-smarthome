package com.zhijia.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.zhijia.app.R

enum class ZhijiaDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Home("home", R.string.tab_home, Icons.Filled.Home),
    Scenes("scenes", R.string.tab_scenes, Icons.Filled.AutoAwesome),
    Settings("settings", R.string.tab_settings, Icons.Filled.Settings),
}
