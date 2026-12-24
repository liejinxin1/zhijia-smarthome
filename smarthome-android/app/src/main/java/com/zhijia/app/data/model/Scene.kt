package com.zhijia.app.data.model

enum class SceneIcon {
    /** 建议模板：早晨场景 */
    Morning,
    /** 建议模板：夜间场景 */
    Night,
    /** 用户自建场景 */
    Custom,
    Arrive,
    Leave,
    Sleep,
    Movie,
    ;

    val wire: String
        get() = name

    companion object {
        fun fromWire(wire: String): SceneIcon? =
            entries.firstOrNull { it.wire.equals(wire, ignoreCase = true) }
    }
}

data class Scene(
    val id: String,
    val name: String,
    val summary: String,
    val icon: SceneIcon,
)
