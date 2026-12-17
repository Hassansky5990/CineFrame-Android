package com.cineframe.app.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.cineframe.app.ui.components.FrameMark
import com.cineframe.app.ui.theme.*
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
    onOpenLab: () -> Unit,
    onClearLibrary: () -> Unit,
    onExportBackup: () -> String,
    onRestoreBackup: (String) -> Unit,
    onBackupSaved: () -> Unit,
    onBackupFailed: () -> Unit,
) {
    val context = LocalContext.current
    var revealKey by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()
    var cacheText by remember { mutableStateOf<String?>(null) }
    var clearingCache by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        cacheText = withContext(Dispatchers.IO) {
            runCatching { coil.Coil.imageLoader(context).diskCache?.size?.let { formatCacheBytes(it) } }.getOrNull() ?: "Unavailable"
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val text = onExportBackup()
            val saved = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } }
                    .getOrNull() != null
            }
            if (saved) onBackupSaved() else onBackupFailed()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }
                    .getOrNull()
            }
            if (text != null) pendingRestore = text else onBackupFailed()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(CanvasColor)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ProgramHeader("Settings", onBack = onBack)

        Group("TMDB access") {
            Text(
                if (state.hasKey) "Your catalog key is set. Paste another TMDB API key (v3) to replace it."
                else "Enter your TMDB API key (v3) to load the catalog.",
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
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    if (state.keySavedFlash) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(5.dp))
                        Text("Saved", fontWeight = FontWeight.Bold)
                    } else {
                        Text("Save key", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.themoviedb.org/settings/api")))
                    }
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
                savedFlash = state.baseSavedFlash,
            )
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
            HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 4.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(SoftShape)
                    .clickable(role = Role.Button, onClick = onOpenLab)
                    .heightIn(min = 64.dp)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Speed, contentDescription = null, tint = Accent, modifier = Modifier.size(22.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Server lab", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Test which servers actually start playback fastest on this device.",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = TextMuted)
            }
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
                "Watchlist, continue-watching, server health and server lab results are stored locally. Clearing them can't be undone.",
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { exportLauncher.launch("cineframe-backup.json") }) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                    Text("Back up", Modifier.padding(start = 5.dp))
                }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) {
                    Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(17.dp))
                    Text("Restore", Modifier.padding(start = 5.dp))
                }
            }
            state.backupMessage?.let { message ->
                Text(message, color = Plum, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Hairline, modifier = Modifier.padding(vertical = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Image cache", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(if (clearingCache) "Clearing…" else cacheText ?: "Measuring…", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                }
                TextButton(enabled = !clearingCache && cacheText != null, onClick = {
                    coroutineScope.launch {
                        clearingCache = true
                        try {
                            cacheText = withContext(Dispatchers.IO) {
                                runCatching {
                                    val loader = coil.Coil.imageLoader(context)
                                    loader.memoryCache?.clear()
                                    loader.diskCache?.clear()
                                    loader.diskCache?.size?.let { formatCacheBytes(it) } ?: "No disk cache"
                                }.getOrDefault("Couldn’t clear the image cache")
                            }
                        } finally { clearingCache = false }
                    }
                }) { Text("Clear", color = TextMuted) }
            }
        }

        Group("About") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FrameMark(Modifier.size(32.dp), Plum)
                Column(Modifier.padding(start = 10.dp)) {
                    Text("CineFrame", color = Ink, style = MaterialTheme.typography.headlineMedium)
                    Text("Android · ${BuildConfig.VERSION_NAME}", color = MutedInk, style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Playback comes from third-party servers. CineFrame hosts no media.",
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

        Spacer(Modifier.height(24.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = Enamel,
            title = { Text("Clear local library?", color = TextPrimary) },
            text = {
                Text(
                    "This removes your watchlist, viewing history, ratings, recent searches, server history and server lab results from this device.",
                    color = TextMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onClearLibrary()
                    confirmClear = false
                }) { Text("Delete", color = Red) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = TextMuted) }
            },
        )
    }

    pendingRestore?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            containerColor = Enamel,
            title = { Text("Restore this backup?", color = TextPrimary) },
            text = {
                Text(
                    "Your current watchlist, viewing history, ratings, server health, server lab results and tastes are replaced by the backup.",
                    color = TextMuted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRestoreBackup(text)
                    pendingRestore = null
                }) { Text("Restore", color = Plum) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("Cancel", color = TextMuted) }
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
    savedFlash: Boolean,
) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(SoftShape)
                .clickable(onClick = onToggle)
                .heightIn(min = 48.dp).padding(vertical = 6.dp),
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
                    placeholder = { Text("https://api.themoviedb.org/3", color = TextMuted) },
                    singleLine = true,
                    shape = SoftShape,
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onSaveBaseUrl) {
                    if (savedFlash) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(17.dp), tint = TextPrimary)
                        Spacer(Modifier.size(5.dp))
                        Text("Saved", color = TextPrimary)
                    } else {
                        Text("Save base URL", color = TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        Text(title, color = TextPrimary, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .clip(CardShape).background(Panel).border(1.dp, Hairline, CardShape)
                .padding(horizontal = 16.dp, vertical = 10.dp)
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
                checkedTrackColor = Accent,
                checkedThumbColor = Enamel,
                uncheckedTrackColor = SurfaceHigh,
                uncheckedThumbColor = TextMuted,
            ),
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedBorderColor = Accent,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    cursorColor = Accent,
    focusedLabelColor = TextMuted,
    unfocusedLabelColor = TextMuted,
)

private fun formatCacheBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${kb.toInt()} KB"
    return String.format(java.util.Locale.US, "%.1f MB", kb / 1024.0)
}
