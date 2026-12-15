package com.cineframe.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

val Paper = Color(0xFFF9F5F3)
val Enamel = Color(0xFFFFFCFA)
val Ink = Color(0xFF281D29)
val MutedInk = Color(0xFF66565F)
val Plum = Color(0xFF5A2848)
val Petal = Color(0xFFF5C8D9)
val Blush = Color(0xFFF1E1E6)
val Velvet = Color(0xFF381E33)
val Stage = Color(0xFF19131A)

val CanvasColor: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background
val Panel: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surface
val SurfaceHigh: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceVariant
val TextPrimary: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurface
val TextMuted: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
val Accent: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary
val Hairline: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outlineVariant
val Red: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.error
val Gold = Color(0xFF80521C)
val Green: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.tertiary
