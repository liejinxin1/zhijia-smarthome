package com.zhijia.app.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.zhijia.app.data.model.Scene
import com.zhijia.app.data.model.SceneIcon
import com.zhijia.app.data.session.AuthSession
import com.zhijia.app.data.storage.HomeSceneStore
import com.zhijia.app.data.storage.SavedSceneRecord

/** 首页场景列表：读本机 [HomeSceneStore]，不展示任何预置示例场景。 */
class HomeScenesViewModel(
    private val session: AuthSession,
    private val sceneStore: HomeSceneStore,
) : ViewModel() {
    var records by mutableStateOf<List<SavedSceneRecord>>(emptyList())
        private set

    fun reload() {
        val homeId = session.currentHomeId() ?: run {
            records = emptyList()
            return
        }
        records = sceneStore.list(homeId)
    }

    fun addScene(record: SavedSceneRecord): Boolean {
        val homeId = session.currentHomeId() ?: return false
        val ok = sceneStore.add(homeId, record)
        if (ok) reload()
        return ok
    }

    fun uiItems(): List<HomeSceneItem> = records.map { HomeSceneItem(it, it.toDisplayScene()) }
}

data class HomeSceneItem(
    val record: SavedSceneRecord,
    val display: Scene,
)

fun SavedSceneRecord.toDisplayScene(): Scene {
    val count = deviceActions.size
    val summary = when {
        count > 0 -> "${count} 台设备"
        else -> "暂无设备"
    }
    return Scene(id = id, name = name, summary = summary, icon = icon)
}