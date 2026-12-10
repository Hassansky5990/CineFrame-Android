package com.cineframe.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cineframe.app.ui.CineFrameRoot
import com.cineframe.app.ui.theme.CineFrameTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        (application as CineFrameApplication).container.incomingIntents.value = intent
        setContent {
            CineFrameTheme {
                CompositionLocalProvider(LocalLifecycleOwner provides this) {
                    CineFrameRoot()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        (application as CineFrameApplication).container.incomingIntents.value = intent
    }
}
