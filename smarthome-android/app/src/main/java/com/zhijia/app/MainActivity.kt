package com.zhijia.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.zhijia.app.di.LocalAppGraph
import com.zhijia.app.ui.ZhijiaApp
import com.zhijia.app.ui.theme.ZhijiaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val graph = (application as ZhijiaApplication).graph
        setContent {
            CompositionLocalProvider(LocalAppGraph provides graph) {
                ZhijiaTheme {
                    ZhijiaApp()
                }
            }
        }
    }
}
