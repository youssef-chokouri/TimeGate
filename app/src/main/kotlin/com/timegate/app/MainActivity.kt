package com.timegate.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.timegate.app.ui.nav.TimeGateNavHost
import com.timegate.app.ui.theme.TimeGateTheme
import com.timegate.platform.enforce.MonitorService
import com.timegate.platform.surface.EXTRA_SCREEN
import com.timegate.platform.surface.SCREEN_REPORT
import com.timegate.platform.tracking.IngestionWorker
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        // Usage access may have just been granted in settings.
        IngestionWorker.schedule(this)
        MonitorService.startIfNeeded(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only on a fresh start: a recreated activity keeps the screen the user was on.
        val openReport = savedInstanceState == null && intent.getStringExtra(EXTRA_SCREEN) == SCREEN_REPORT
        setContent {
            TimeGateTheme {
                TimeGateNavHost(openReport)
            }
        }
    }
}
