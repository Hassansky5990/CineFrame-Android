package com.cineframe.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val CineFrameColors = darkColorScheme(
    primary = Red,
    onPrimary = TextPrimary,
    primaryContainer = RedDeep,
    onPrimaryContainer = TextPrimary,
    secondary = Gold,
    onSecondary = Black,
    background = Black,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = TextMuted,
    outline = Hairline,
    outlineVariant = Hairline,
    error = Red,
)

@Composable
fun CineFrameTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            var ctx: android.content.Context? = view.context
            var activity: Activity? = null
            while (ctx != null) {
                if (ctx is Activity) { activity = ctx; break }
                ctx = (ctx as? android.content.ContextWrapper)?.baseContext
            }
            val window = activity?.window
            if (window != null) {
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }
    MaterialTheme(
        colorScheme = CineFrameColors,
        typography = CineFrameTypography,
        content = content,
    )
}
