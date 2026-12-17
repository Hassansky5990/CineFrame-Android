package com.cineframe.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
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
        val container = (application as CineFrameApplication).container
        container.incomingIntents.value = intent
        maybeRequestNotificationPermission()
        setContent {
            CineFrameTheme {
                CompositionLocalProvider(LocalLifecycleOwner provides this) {
                    CineFrameRoot()
                }
            }
        }
    }

    internal fun maybeRequestNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return
        val container = (application as CineFrameApplication).container
        val settings = container.settings
        if (!settings.onboardingDone) return
        if (settings.notifAsked) return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        settings.notifAsked = true
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_NOTIFICATIONS)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val container = (application as CineFrameApplication).container
        if (container.pipEligible && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                enterPictureInPictureMode(
                    PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .build()
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        (application as CineFrameApplication).container.incomingIntents.value = intent
    }

    private companion object {
        const val REQUEST_NOTIFICATIONS = 42
    }
}
