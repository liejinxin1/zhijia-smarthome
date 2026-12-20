package com.zhijia.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * CoShell 圆角（截图取样近似）：主按钮圆角约为按钮高度的四分之一。
 * [small]=12dp 供 [OutlinedTextField] 与 [ZhijiaButtonShape] 使用；
 * Material3 1.4 的 [androidx.compose.material3.Button] 默认仍是胶囊形，须用 [ZhijiaButton] 封装。
 * [medium]=16dp 为 [Card] 默认形，会读取本主题 [Shapes.medium]。
 */
val ZhijiaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)