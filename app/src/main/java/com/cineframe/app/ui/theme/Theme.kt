package com.cineframe.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

internal val CatalogColors = lightColorScheme(
    primary = Plum, onPrimary = Enamel, primaryContainer = Blush, onPrimaryContainer = Plum,
    secondary = MutedInk, onSecondary = Enamel, secondaryContainer = Blush, onSecondaryContainer = Ink,
    background = Paper, onBackground = Ink, surface = Enamel, onSurface = Ink,
    surfaceVariant = Color(0xFFEFE7E6), onSurfaceVariant = MutedInk,
    outline = Color(0xFF8E7D87), outlineVariant = Color(0xFFDCCFD3), error = Color(0xFF972F44),
    tertiary = Color(0xFF175C43), onTertiary = Enamel,
    tertiaryContainer = Color(0xFFD5EFE3), onTertiaryContainer = Color(0xFF07301F),
    surfaceTint = Plum,
)

internal val AuditoriumColors = darkColorScheme(
    primary = Petal, onPrimary = Velvet, primaryContainer = Velvet, onPrimaryContainer = Enamel,
    secondary = Petal, onSecondary = Velvet, secondaryContainer = Velvet, onSecondaryContainer = Enamel,
    background = Stage, onBackground = Enamel, surface = Color(0xFF261D28), onSurface = Enamel,
    surfaceVariant = Color(0xFF352936), onSurfaceVariant = Color(0xFFD5C5CD),
    outline = Color(0xFFA2909C), outlineVariant = Color(0xFF50414C), error = Color(0xFFFFB3BD),
    tertiary = Color(0xFFB3DFCE), onTertiary = Velvet,
    tertiaryContainer = Color(0xFF20483A), onTertiaryContainer = Color(0xFFD3F2E3),
    surfaceTint = Petal,
)

@Composable
fun CineFrameTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = CatalogColors, typography = CineFrameTypography, content = content)
}

@Composable
fun AuditoriumTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AuditoriumColors, typography = CineFrameTypography, content = content)
}

@Composable
fun SystemBarTone(inPlayer: Boolean) {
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
                window.navigationBarColor = if (android.os.Build.VERSION.SDK_INT < 26) Stage.toArgb() else android.graphics.Color.TRANSPARENT
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !inPlayer
                    isAppearanceLightNavigationBars = !inPlayer
                }
            }
        }
    }
}
