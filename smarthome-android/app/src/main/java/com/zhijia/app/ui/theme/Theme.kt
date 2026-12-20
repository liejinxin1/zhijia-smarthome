package com.zhijia.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 浅色：灰底 + 白卡片 + 薄荷绿主按钮（色值见 [Color.kt] 注释，均为截图近似取样）。
 */
private val LightColors = lightColorScheme(
    primary = CoShellMint,
    onPrimary = CoShellOnMint,
    primaryContainer = CoShellMintContainer,
    onPrimaryContainer = CoShellOnMintContainer,
    secondary = Color(0xFF5C6B66),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2ECE8),
    onSecondaryContainer = CoShellInk,
    tertiary = Color(0xFF6B7C75),
    onTertiary = Color.White,
    background = CoShellCanvas,
    onBackground = CoShellInk,
    surface = CoShellSurface,
    onSurface = CoShellInk,
    surfaceVariant = Color(0xFFEFEFEF),
    onSurfaceVariant = CoShellInkMuted,
    outline = CoShellOutline,
    // 列表/设置等处常用的容器层级：保持白卡片浮在灰底上
    surfaceContainerLowest = CoShellCanvas,
    surfaceContainerLow = CoShellSurface,
    surfaceContainer = Color(0xFFF0F0F0),
    surfaceContainerHigh = Color(0xFFEAEAEA),
    surfaceContainerHighest = Color(0xFFE4E4E4),
)

private val DarkColors = darkColorScheme(
    primary = CoShellMintDark,
    onPrimary = CoShellOnMintDark,
    primaryContainer = Color(0xFF1A4D3D),
    onPrimaryContainer = CoShellMintContainer,
    secondary = Color(0xFFB8C8C2),
    onSecondary = Color(0xFF1A2824),
    secondaryContainer = Color(0xFF2D3D38),
    onSecondaryContainer = Color(0xFFD8E8E2),
    tertiary = Color(0xFFAAC4BA),
    onTertiary = Color(0xFF1A2E28),
    background = CoShellCanvasDark,
    onBackground = CoShellInkDark,
    surface = CoShellSurfaceDark,
    onSurface = CoShellInkDark,
    surfaceVariant = Color(0xFF2A2A2A),
    onSurfaceVariant = CoShellInkMutedDark,
    outline = Color(0xFF5A5A5A),
    surfaceContainerLowest = CoShellCanvasDark,
    surfaceContainerLow = CoShellSurfaceDark,
    surfaceContainer = Color(0xFF242424),
    surfaceContainerHigh = Color(0xFF2C2C2C),
    surfaceContainerHighest = Color(0xFF363636),
)

@Composable
fun ZhijiaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = ZhijiaTypography,
        shapes = ZhijiaShapes,
        content = content,
    )
}