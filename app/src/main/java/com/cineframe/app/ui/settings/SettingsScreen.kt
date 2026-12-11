package com.cineframe.app.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.cineframe.app.BuildConfig
import com.cineframe.app.ui.components.ProgramHeader
import com.cineframe.app.ui.theme.Black
import com.cineframe.app.ui.theme.Hairline
import com.cineframe.app.ui.theme.Iris
import com.cineframe.app.ui.theme.PillShape
import com.cineframe.app.ui.theme.SoftShape
import com.cineframe.app.ui.theme.SurfaceHigh
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(coil.annotation.ExperimentalCoilApi::class)
@Composable
fun SettingsScreen(
    state: SettingsState,
    onBack: () -> Unit,
    onApiKeyChange: (String) -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onSaveApiKey: () -> Unit,
    onSaveBaseUrl: () -> Unit,
    onToggleAdvanced: () -> Unit,
    onDataSaverChange: (Boolean) -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onClearLibrary: () -> Unit,
) {
    val context = LocalContext.current
    var revealKey by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    var cacheText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        cacheText = withContext(Dispatchers.IO) {
            runCatching { coil.Coil.imageLoader(context).diskCache?.size?.let { formatCacheBytes(it) } }.getOrNull()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Black)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ProgramHeader("Settings", onBack = onBack)

        if (!state.hasKey) {
        Group("TMDB access") {
            Text(
                "Enter your TMDB API key (v3) to load the catalog.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.apiKey,
                onValueChange = onApiKeyChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("TMDB API key") },
                singleLine = true,
                shape = SoftShape,
                visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { revealKey = !revealKey }) {
                        Icon(
                            if (revealKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (revealKey) "Hide key" else "Show key",
                            tint = TextMuted,
                        )
                    }
                },
                colors = fieldColors(),
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onSaveApiKey,
                    shape = PillShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Black),
                ) {
                    if (state.savedFlash) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(5.dp))
                        Text("Saved", fontWeight = FontWeight.Bold)
                    } else {
                        Text("Save key", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.themoviedb.org/settings/api")))
                }) {
                    Text("Get a key", color = TextMuted)
                    Spacer(Modifier.size(3.dp))
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            AdvancedSection(
                open = state.advancedOpen,
                onToggle = onToggleAdvanced,
                baseUrl = state.apiBaseUrl,
                onBaseUrlChange = onBaseUrlChange,
                onSaveBaseUrl = onSaveBaseUrl,
            )
        }
        }

        Group("Playback") {
            ToggleRow(
                title = "Data saver",
                subtitle = "Load smaller posters and film stills.",
                checked = state.dataSaver,
                onChange = onDataSaverChange,
            )
            HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 4.dp))
            ToggleRow(
                title = "Autoplay next episode",
                subtitle = "Queue the next one when an episode ends.",
                checked = state.autoplayNext,
                onChange = onAutoplayChange,
            )
        }

        Group("Storage") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("On this device", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${state.watchlistCount} in watchlist · ${state.historyCount} in history",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                IconButton(onClick = { confirmClear = true }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear library", tint = TextMuted)
                }
            }
            Text(
                "Watchlist, continue-watching and server health are stored locally. Clearing them can't be undone.",
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Image cache", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(cacheText ?: "…", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(onClick = {
                    coroutineScope.launch {
                        cacheText = withContext(Dispatchers.IO) {
                            runCatching {
                                val loader = coil.Coil.imageLoader(context)
                                loader.memoryCache?.clear()
                                loader.diskCache?.clear()
                                loader.diskCache?.size?.let { formatCacheBytes(it) }
                            }.getOrNull() ?: "0 KB"
                        }
                    }
                }) { Text("Clear", color = TextMuted) }
            }
        }

        Group("About") {
            Text("CineFrame for Android", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
            Text("Version ${BuildConfig.VERSION_NAME}", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            Text(
                "A native client for discovering movies and series, built for phones and tablets. Playback is handled by third-party embed services; CineFrame hosts no media.",
                color = TextMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Metadata and artwork from TMDB. This product uses the TMDB API but is not endorsed or certified by TMDB.",
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
        }

        Spacer(Modifier.height(110.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = SurfaceHigh,
            title = { Text("Clear local library?", color = TextPrimary) },
            text = {
                Text(
                    "This removes your watchlist, viewing history, ratings, recent searches and server history from this device.",
                    color = TextMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onClearLibrary()
                    confirmClear = false
                }) { Text("Delete", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = TextMuted) }
            },
        )
    }
}

@Composable
private fun AdvancedSection(
    open: Boolean,
    onToggle: () -> Unit,
    baseUrl: String,
    onBaseUrlChange: (String) -> Unit,
    onSaveBaseUrl: () -> Unit,
) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(SoftShape)
                .clickable(onClick = onToggle)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Advanced: custom API base", color = TextMuted, style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.weight(1f))
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = TextMuted,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = if (open) 180f else 0f },
            )
        }
        AnimatedVisibility(visible = open) {
            Column {
                Text(
                    "For self-hosted TMDB proxies. Leave empty to talk to TMDB directly.",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = onBaseUrlChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Base URL") },
                    placeholder = { Text("https://api.themoviedb.org/3", color = TextMuted.copy(alpha = 0.5f)) },
                    singleLine = true,
                    shape = SoftShape,
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onSaveBaseUrl) { Text("Save base URL", color = TextPrimary) }
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(title, color = Iris, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) { content() }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp)
        .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = TextMuted, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Iris,
                checkedThumbColor = Black,
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f),
                uncheckedThumbColor = TextMuted,
            ),
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedBorderColor = Color.White.copy(alpha = 0.5f),
    unfocusedBorderColor = Hairline,
    cursorColor = Color.White,
    focusedLabelColor = TextMuted,
    unfocusedLabelColor = TextMuted,
)

private fun formatCacheBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${kb.toInt()} KB"
    return String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0)
}
