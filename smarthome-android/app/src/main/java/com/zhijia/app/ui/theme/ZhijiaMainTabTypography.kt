package com.zhijia.app.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 首页 / 房间 / 我的 顶栏标题（不改全局 headlineMedium，避免影响登录等页） */
val ZhijiaMainTabPageTitle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    lineHeight = 32.sp,
)

/** 列表卡片、场景行图标外圈（设计约 32dp） */
val CoShellCardIconBadgeSize = 32.dp

/** 列表卡片、场景行内部图形（设计约 20dp） */
val CoShellCardIconGraphicSize = 20.dp

/** 首页右上角加号可视圆（设计 32dp） */
val CoShellHomeAddButtonVisualSize = 32.dp