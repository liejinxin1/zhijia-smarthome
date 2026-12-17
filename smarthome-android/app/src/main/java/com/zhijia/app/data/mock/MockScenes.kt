package com.zhijia.app.data.mock

import com.zhijia.app.data.model.Scene
import com.zhijia.app.data.model.SceneIcon

/**
 * 场景只做展示。执行应以后接到智家架构，这里不发任何控制指令。
 */
fun mockScenes(): List<Scene> = listOf(
    Scene(
        id = "arrive",
        name = "回家",
        summary = "打开常用灯，拉开窗帘（示例）",
        icon = SceneIcon.Arrive,
    ),
    Scene(
        id = "leave",
        name = "离家",
        summary = "关闭灯和空调（示例）",
        icon = SceneIcon.Leave,
    ),
    Scene(
        id = "sleep",
        name = "睡眠",
        summary = "关掉主灯，保留必要设备（示例）",
        icon = SceneIcon.Sleep,
    ),
    Scene(
        id = "movie",
        name = "观影",
        summary = "调暗客厅灯光（示例）",
        icon = SceneIcon.Movie,
    ),
)
