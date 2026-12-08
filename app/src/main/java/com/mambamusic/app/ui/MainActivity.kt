package com.mambamusic.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.mambamusic.app.data.Settings

class MainActivity : ComponentActivity() {

    private val connection = PlayerConnection()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
        setContent {
            val settings by Settings.state.collectAsState()
            SideEffect {
                val c = WindowCompat.getInsetsController(window, window.decorView)
                c.isAppearanceLightStatusBars = !settings.dark
                c.isAppearanceLightNavigationBars = !settings.dark
            }
            MambaTheme(settings) { MambaRoot(connection) }
        }
    }

    override fun onStart() {
        super.onStart()
        connection.connect(this)
    }

    override fun onStop() {
        connection.disconnect()
        super.onStop()
    }
}
