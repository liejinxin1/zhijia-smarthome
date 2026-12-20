package com.zhijia.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * CoShell 圆角：截图主按钮圆角约为按钮高度的四分之一。
 * Material3 默认填充按钮高约 40dp，此处 [small]=12dp 作按钮与 [OutlinedTextField] 默认形；
 * [medium]=16dp 作 [Card] 等卡片默认形。
 */
val ZhijiaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)