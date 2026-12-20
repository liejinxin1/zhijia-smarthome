package com.zhijia.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * CoShell 风格色板（从附件登录流程截图 `01_login_signup_flow.png` 取样，非 Figma 精确稿）。
 * 主色薄荷绿约 #34E0A1；按钮字色偏深 #101010；画板底 #F5F5F5；卡片/输入框面 #FFFFFF。
 */

/** 主色：主按钮、强调色（截图薄荷绿） */
val CoShellMint = Color(0xFF34E0A1)

/** 主色上的文字：截图里 LOGIN 等为深色而非白字 */
val CoShellOnMint = Color(0xFF101010)

/** 主色浅底：欢迎页图标底、次要强调容器 */
val CoShellMintContainer = Color(0xFFD4FAEB)

val CoShellOnMintContainer = Color(0xFF101010)

/** 页面底色（截图画板灰） */
val CoShellCanvas = Color(0xFFF5F5F5)

/** 卡片、输入框等表面（截图白底） */
val CoShellSurface = Color(0xFFFFFFFF)

/** 标题与正文主色 */
val CoShellInk = Color(0xFF101010)

/** 说明、占位等次要文字（截图灰色取样约 #8E8E8E） */
val CoShellInkMuted = Color(0xFF8E8E8E)

/** 分割线、描边 */
val CoShellOutline = Color(0xFFD9D9D9)

/** 欢迎页顶部深色装饰区（登录流程截图取样近似，无照片时用纯色块代替） */
val CoShellWelcomeHero = Color(0xFF1C1C1C)

/** 登录流程输入框、分段切换底条：浅灰填充（截图 Email 框取样约 #F8F8F8） */
val CoShellFieldFill = Color(0xFFF8F8F8)

/** 登录 / 验证码 / 创建家庭页页面底（截图 SIGN IN 画板白底 #FFFFFF，不改全局灰底主题） */
val CoShellAuthPageBackground = CoShellSurface

// 深色模式：保留可读对比，主色仍偏薄荷绿
val CoShellMintDark = Color(0xFF5AE8B5)
val CoShellOnMintDark = Color(0xFF101010)
val CoShellCanvasDark = Color(0xFF121212)
val CoShellSurfaceDark = Color(0xFF1E1E1E)
val CoShellInkDark = Color(0xFFE8E8E8)
val CoShellInkMutedDark = Color(0xFFAAAAAA)