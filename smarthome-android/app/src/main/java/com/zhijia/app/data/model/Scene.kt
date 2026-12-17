package com.zhijia.app.data.model

enum class SceneIcon {
    Arrive,
    Leave,
    Sleep,
    Movie,
}

data class Scene(
    val id: String,
    val name: String,
    val summary: String,
    val icon: SceneIcon,
)
