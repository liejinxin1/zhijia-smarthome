package com.zhijia.app.ui.theme

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/**
 * CoShell 风格按钮圆角（约 12dp，与 [ZhijiaShapes.small] 一致）。
 *
 * Material3 1.4 里 [Button]、[OutlinedButton]、[TextButton] 的默认 shape 来自
 * [ButtonDefaults] 的胶囊形 CornerFull，**不会**读取 [MaterialTheme.shapes]。
 * 因此通过 [ZhijiaButton] / [ZhijiaOutlinedButton] / [ZhijiaTextButton] 统一指定圆角。
 */
val ZhijiaButtonShape: Shape get() = ZhijiaShapes.small

@Composable
fun ZhijiaButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ZhijiaButtonShape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors,
        content = content,
    )
}

@Composable
fun ZhijiaOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ZhijiaButtonShape,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors,
        content = content,
    )
}

@Composable
fun ZhijiaTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ZhijiaButtonShape,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        colors = colors,
        content = content,
    )
}