package com.zhijia.app

import android.app.Application
import com.zhijia.app.di.AppGraph

class ZhijiaApplication : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        graph.start()
    }
}
