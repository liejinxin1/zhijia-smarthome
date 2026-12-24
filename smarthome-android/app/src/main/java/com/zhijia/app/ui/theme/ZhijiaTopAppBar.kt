package com.zhijia.app.ui.theme

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable

/**
 * 嵌在 [com.zhijia.app.ui.ZhijiaApp] 主 Scaffold 内的子页顶栏。
 * 根 Scaffold 的 contentPadding 已包含状态栏高度，此处不再重复 inset。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZhijiaNestedTopAppBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = title,
        navigationIcon = navigationIcon,
        actions = actions,
        windowInsets = WindowInsets(0, 0, 0, 0),
    )
}