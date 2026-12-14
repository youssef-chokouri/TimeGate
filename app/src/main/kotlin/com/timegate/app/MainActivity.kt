package com.timegate.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.timegate.app.ui.nav.TimeGateNavHost
import com.timegate.app.ui.theme.TimeGateTheme
import com.timegate.platform.enforce.MonitorService
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        MonitorService.startIfNeeded(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TimeGateTheme {
                TimeGateNavHost()
            }
        }
    }
}
