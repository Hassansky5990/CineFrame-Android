package com.cineframe.app.ui.player

import android.annotation.SuppressLint
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cineframe.app.data.AudioTrack
import com.cineframe.app.data.PLAYBACK_PROBE_JS
import com.cineframe.app.data.ProbeResult
import com.cineframe.app.data.ProviderLab
import com.cineframe.app.data.ProviderStat
import com.cineframe.app.data.Providers
import com.cineframe.app.data.StreamProvider
import com.cineframe.app.data.SubtitleTrack
import com.cineframe.app.ui.components.FrameMark
import com.cineframe.app.ui.theme.Accent
import com.cineframe.app.ui.theme.CanvasColor
import com.cineframe.app.ui.theme.Hairline
import com.cineframe.app.ui.theme.Panel
import com.cineframe.app.ui.theme.Petal
import com.cineframe.app.ui.theme.Stage
import com.cineframe.app.ui.theme.Velvet
import com.cineframe.app.ui.theme.CardShape
import com.cineframe.app.ui.theme.Green
import com.cineframe.app.ui.theme.PillShape
import com.cineframe.app.ui.theme.Red
import com.cineframe.app.ui.theme.SoftShape
import com.cineframe.app.ui.theme.SurfaceHigh
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary

/** Rows shown per track column; the full ranked list stays below it. */
private const val COLUMN_LIMIT = 5

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PlayerScreen(
    state: PlayerState,
    onBack: () -> Unit,
    onPageFinished: (Int) -> Unit,
    onWebError: (Int) -> Unit,
    onProgress: (Int, Int, Int) -> Unit,
    onHeartbeat: (Int) -> Unit,
    onPlaybackStarted: (Int, Int) -> Unit,
    onPlaybackEnded: (Int) -> Unit,
    onNextServer: () -> Unit,
    onRetry: () -> Unit,
    onOpenProviderSheet: () -> Unit,
    onCloseProviderSheet: () -> Unit,
    onSwitchProvider: (String) -> Unit,
    onSelectAudio: (AudioTrack) -> Unit,
    onSelectSubtitle: (SubtitleTrack) -> Unit,
    onPlayTrack: (String, AudioTrack) -> Unit,
    onRunDiagnostics: () -> Unit,
    onTestTitle: () -> Unit,
    onNextEpisode: () -> Unit,
    onPreviousEpisode: () -> Unit,
    onSaveProgress: () -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) {
        generateSequence<Context>(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<ComponentActivity>().firstOrNull()
    }
    var inPip by remember(activity) { mutableStateOf(activity?.isInPictureInPictureMode == true) }
    DisposableEffect(activity) {
        val observer = Consumer<PictureInPictureModeChangedInfo> { inPip = it.isInPictureInPictureMode }
        activity?.addOnPictureInPictureModeChangedListener(observer)
        onDispose { activity?.removeOnPictureInPictureModeChangedListener(observer) }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var webView by remember { mutableStateOf<WebView?>(null) }
    var customView by remember { mutableStateOf<View?>(null) }
    var customCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val exitFullscreen = {
        customCallback?.onCustomViewHidden()
        customView = null
        customCallback = null
    }

    BackHandler(enabled = !inPip) {
        when {
            customView != null -> exitFullscreen()
            state.providerSheetOpen -> onCloseProviderSheet()
            else -> {
                onSaveProgress()
                onBack()
            }
        }
    }

    DisposableEffect(customView) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (customView != null) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (customView != null) {
                if (window != null) WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    onSaveProgress()
                    if (activity?.isInPictureInPictureMode != true) webView?.onPause()
                }
                Lifecycle.Event.ON_RESUME -> webView?.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(state.url, state.webLoading, state.allFailed, state.waitingForNetwork) {
        val container = (context.applicationContext as? com.cineframe.app.CineFrameApplication)?.container
        container?.pipEligible = state.url.isNotBlank() && !state.webLoading && !state.allFailed && !state.waitingForNetwork
        onDispose { container?.pipEligible = false }
    }

    DisposableEffect(Unit) {
        onDispose {
            exitFullscreen()
            onSaveProgress()
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(CanvasColor)
    ) {
        val portrait = maxHeight > maxWidth && maxHeight >= 450.dp && !inPip
        val showChrome = !inPip && customView == null
        val showError = state.allFailed || state.waitingForNetwork || (state.error != null && state.url.isBlank())
        Column(Modifier.fillMaxSize()) {
            if (showChrome) TopBar(
                title = if (portrait) "Screening room" else state.title.ifBlank { "Player" },
                subtitle = if (portrait) "" else state.providerLabel,
                onBack = { onSaveProgress(); onBack() }, onTune = onOpenProviderSheet,
            )
            Box(if (portrait && !showError) Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)
                else Modifier.fillMaxWidth().weight(1f).background(Color.Black)) {
                if (state.url.isNotBlank() && !showError) key(state.attempt) {
                    val attempt = state.attempt
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                setBackgroundColor(android.graphics.Color.BLACK)
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.databaseEnabled = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.javaScriptCanOpenWindowsAutomatically = false
                                settings.setSupportMultipleWindows(false)
                                settings.cacheMode = WebSettings.LOAD_DEFAULT
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                                val main = android.os.Handler(android.os.Looper.getMainLooper())
                                addJavascriptInterface(object {
                                    @JavascriptInterface
                                    fun post(seconds: Int, duration: Int) {
                                        main.post {
                                            onProgress(attempt, seconds, duration)
                                        }
                                    }

                                    @JavascriptInterface
                                    fun alive() {
                                        main.post {
                                            onHeartbeat(attempt)
                                        }
                                    }

                                    @JavascriptInterface
                                    fun started(confirmationMs: Int) {
                                        main.post { onPlaybackStarted(attempt, confirmationMs) }
                                    }

                                    @JavascriptInterface
                                    fun ended() {
                                        main.post {
                                            onPlaybackEnded(attempt)
                                        }
                                    }
                                }, "CFBridge")

                                webViewClient = object : WebViewClient() {
                                    override fun onPageCommitVisible(view: WebView?, url: String?) {
                                        view?.evaluateJavascript(PLAYBACK_PROBE_JS, null)
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        onPageFinished(attempt)
                                        view?.evaluateJavascript(PLAYBACK_PROBE_JS, null)
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        if (request?.isForMainFrame == true) onWebError(attempt)
                                    }

                                    override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, response: android.webkit.WebResourceResponse?) {
                                        if (request?.isForMainFrame == true && (response?.statusCode ?: 0) >= 400) onWebError(attempt)
                                    }

                                    override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                                        onWebError(attempt)
                                        return true
                                    }

                                    override fun onReceivedSslError(
                                        view: WebView?,
                                        handler: android.webkit.SslErrorHandler?,
                                        error: android.net.http.SslError?,
                                    ) {
                                        handler?.cancel()
                                        if (error?.url == view?.url || error?.url == state.url) onWebError(attempt)
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        return request?.url?.scheme != "https"
                                    }
                                }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                        if (customView != null) {
                                            callback?.onCustomViewHidden()
                                            return
                                        }
                                        customView = view
                                        customCallback = callback
                                    }

                                    override fun onHideCustomView() {
                                        customView = null
                                        customCallback = null
                                    }

                                    override fun onPermissionRequest(request: android.webkit.PermissionRequest?) {
                                        request?.deny()
                                    }
                                }

                                webView = this
                                loadUrl(state.url)
                            }
                        },
                        onReset = null,
                        onRelease = { view ->
                            if (webView === view) { exitFullscreen(); webView = null }
                            view.stopLoading()
                            view.removeJavascriptInterface("CFBridge")
                            view.webChromeClient = null
                            view.webViewClient = WebViewClient()
                            view.destroy()
                        },
                    )
                }

                if (state.booting || (state.webLoading && state.error == null)) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(32.dp),
                    )
                }

                if (showError) {
                    Column(
                        Modifier
                            .align(Alignment.Center)
                            .padding(28.dp)
                            .clip(CardShape)
                            .background(Panel)
                            .verticalScroll(rememberScrollState())
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Red, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(when { state.waitingForNetwork -> "Waiting for a connection"; state.item == null -> "Couldn’t open this title"; else -> "No server responded" }, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            state.error ?: "The player will reconnect when you’re online.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        if (!state.waitingForNetwork) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(containerColor = Petal, contentColor = Velvet),
                                shape = PillShape,
                            ) { Text("Retry", fontWeight = FontWeight.Bold) }
                            if (state.url.isNotBlank()) TextButton(onClick = onOpenProviderSheet) { Text("Choose server") }
                        }
                    }
                }
            }
            if (portrait && showChrome && !showError) Column(Modifier.fillMaxWidth().navigationBarsPadding()
                .verticalScroll(rememberScrollState()).padding(20.dp)) {
                if (state.item?.isTv == true) Text("Season ${state.season}, episode ${state.episode}", color = Petal, style = MaterialTheme.typography.labelLarge)
                Text(state.title.ifBlank { "Opening title…" }, color = TextPrimary, style = MaterialTheme.typography.displayLarge)
                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = Hairline)
                Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Playback server", color = TextMuted, style = MaterialTheme.typography.labelMedium)
                        Text(state.providerLabel.ifBlank { "Connecting…" }, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                    }
                    FilledTonalButton(enabled = state.item != null, onClick = onOpenProviderSheet) { Text("Change server") }
                }
                if (state.seasons.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onPreviousEpisode) { Icon(Icons.Rounded.SkipPrevious, null); Text("Previous") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onNextEpisode) { Text("Next episode"); Icon(Icons.Rounded.SkipNext, null) }
                }
                if (state.offerNext) TextButton(onClick = onNextServer) { Text("Video not starting? Try next server") }
            } else if (state.offerNext && showChrome && !showError) {
                TextButton(onClick = onNextServer, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Video not starting? Try next server") }
            }
        }

        state.message?.let { message ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 30.dp)
                    .clip(SoftShape)
                    .background(Panel)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(message, color = TextPrimary, style = MaterialTheme.typography.labelLarge)
            }
        }

        customView?.let { view ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                factory = { ctx ->
                    (view.parent as? ViewGroup)?.removeView(view)
                    FrameLayout(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        addView(view, FrameLayout.LayoutParams(-1, -1))
                    }
                },
                update = { },
            )
        }

        // A lab run can finish while this screen sits in the back stack, so
        // measured speeds are refreshed whenever the sheet becomes visible.
        LaunchedEffect(state.providerSheetOpen) {
            if (state.providerSheetOpen) onOpenProviderSheet()
        }

        if (state.providerSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = onCloseProviderSheet,
                sheetState = sheetState,
                containerColor = Panel,
            ) {
                PlayerSheet(
                    state = state,
                    onSwitchProvider = onSwitchProvider,
                    onSelectAudio = onSelectAudio,
                    onSelectSubtitle = onSelectSubtitle,
                    onPlayTrack = onPlayTrack,
                    onRunDiagnostics = onRunDiagnostics,
                    onTestTitle = onTestTitle,
                    onNextEpisode = onNextEpisode,
                    onPreviousEpisode = onPreviousEpisode,
                    onRetry = onRetry,
                    onOpenExternal = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(state.url))) } },
                    onSetSleepMinutes = onSetSleepMinutes,
                )
            }
        }
    }
}

@Composable
private fun TopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onTune: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Stage)
            .statusBarsPadding()
            .padding(start = 4.dp, end = 8.dp, top = 2.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
        FrameMark(Modifier.size(20.dp), Petal)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) Text(
                subtitle,
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
        IconButton(onClick = onTune) {
            Icon(Icons.Rounded.Tune, contentDescription = "Player settings", tint = Color.White)
        }
    }
}

@Composable
private fun PlayerSheet(
    state: PlayerState,
    onSwitchProvider: (String) -> Unit,
    onSelectAudio: (AudioTrack) -> Unit,
    onSelectSubtitle: (SubtitleTrack) -> Unit,
    onPlayTrack: (String, AudioTrack) -> Unit,
    onRunDiagnostics: () -> Unit,
    onTestTitle: () -> Unit,
    onNextEpisode: () -> Unit,
    onPreviousEpisode: () -> Unit,
    onRetry: () -> Unit,
    onOpenExternal: () -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
    ) {
        Text("Playback servers", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            "Pick a server, or run a page check. Measured playback speed appears once a server has actually started video on this device.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
        )

        if (state.seasons.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Episode", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPreviousEpisode) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous episode", tint = TextPrimary)
                    }
                    Text(
                        "S${state.season} · E${state.episode}",
                        color = TextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    IconButton(onClick = onNextEpisode) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next episode", tint = TextPrimary)
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("Audio", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AudioTrack.entries.forEach { track ->
                val selected = state.audio == track
                Box(
                    Modifier
                        .clip(PillShape)
                        .background(if (selected) Accent else SurfaceHigh)
                        .selectable(selected, role = Role.RadioButton) { onSelectAudio(track) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        track.shortLabel,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else TextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (state.audio == AudioTrack.EnglishDub)
                "Dubs switch tracks on ${Providers.audioProviders.joinToString { it.label }}. Every other server keeps the original audio."
            else "Every server plays the original audio. Pick the dub to reach servers that can change tracks.",
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted,
        )

        Spacer(Modifier.height(14.dp))
        Text("Subtitles", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        LazyRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(SubtitleTrack.entries, key = { it.key }) { track ->
                val selected = state.subtitle == track
                Box(
                    Modifier
                        .clip(PillShape)
                        .background(if (selected) Accent else SurfaceHigh)
                        .selectable(selected, role = Role.RadioButton) { onSelectSubtitle(track) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        track.label,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else TextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Language hints reach ${Providers.subtitleProviders.joinToString { it.label }}. Other players show their own subtitle menu.",
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted,
        )

        Spacer(Modifier.height(14.dp))
        Text("Sleep timer", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        val minutes = state.sleepMinutes
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 15, 30, 60).forEach { m ->
                val selected = minutes == m
                Box(
                    Modifier
                        .clip(PillShape)
                        .background(if (selected) Accent else SurfaceHigh)
                        .selectable(selected, role = Role.RadioButton) { onSetSleepMinutes(m) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text("${m}m", color = if (selected) MaterialTheme.colorScheme.onPrimary else TextPrimary,
                        style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (minutes > 0) {
            Text("Stops playback in $minutes minutes", style = MaterialTheme.typography.labelMedium, color = TextMuted)
        }

        Spacer(Modifier.height(16.dp))
        Text("Servers by track", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(2.dp))
        Text(
            "Sub plays the original audio. Dub switches the track, so its column only lists servers that accept it.",
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted,
        )
        Spacer(Modifier.height(8.dp))
        val providerById = remember { Providers.catalog.associateBy { it.id } }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val subServers = remember(state.subServers) { state.subServers.mapNotNull(providerById::get) }
            val dubServers = remember(state.dubServers) { state.dubServers.mapNotNull(providerById::get) }
            TrackColumn(
                title = "Sub servers",
                providers = subServers.take(COLUMN_LIMIT),
                extra = (subServers.size - COLUMN_LIMIT).coerceAtLeast(0),
                selected = state.provider.takeIf { state.audio == AudioTrack.Original },
                statFor = { state.subSpeeds[it] },
                onPick = { onPlayTrack(it, AudioTrack.Original) },
                modifier = Modifier.weight(1f),
            )
            TrackColumn(
                title = "Dub servers",
                providers = dubServers.take(COLUMN_LIMIT),
                extra = (dubServers.size - COLUMN_LIMIT).coerceAtLeast(0),
                selected = state.provider.takeIf { state.audio == AudioTrack.EnglishDub },
                statFor = { state.dubSpeeds[it] },
                onPick = { onPlayTrack(it, AudioTrack.EnglishDub) },
                modifier = Modifier.weight(1f),
            )
        }

        val ordered = remember(state.ranking) {
            val byId = Providers.catalog.associateBy { it.id }
            val ids = state.ranking.ifEmpty { Providers.defaultOrder }
            ids.mapNotNull { byId[it] }
        }
        val featured = remember(ordered) { ordered.take(6) }
        val more = remember(ordered) { ordered.drop(6) }
        val leaderIds = remember(featured) { featured.map { it.id }.toSet() }
        var showMore by remember(state.item, state.provider, leaderIds) { mutableStateOf(state.provider !in leaderIds) }

        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Playback order", style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f))
            TextButton(onClick = onRunDiagnostics, enabled = state.item != null && !state.diagnosticsRunning && !state.waitingForNetwork) {
                Text(if (state.diagnosticsRunning) "Checked ${state.diagnostics.size}/${Providers.catalog.size}" else "Check pages")
            }
        }
        Text(
            if (state.audio == AudioTrack.EnglishDub)
                "Dub is on, so only servers that can change the audio track are listed. Speed is measured only after decoded video starts."
            else "Tried in this order for this title on this device. Speed is measured only after decoded video starts.",
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted,
        )

        val diagnostics = remember(state.diagnostics) { state.diagnostics.associateBy { it.provider } }
        val fastestId = remember(state.speeds) {
            state.speeds.entries
                .filter { it.value.consecutiveBad == 0 && it.value.ok > 0 && it.value.lastLatencyMs > 0 }
                .minByOrNull { it.value.lastLatencyMs }?.key
        }

        Column(Modifier.selectableGroup()) { featured.forEach { provider ->
            ProviderChoice(
                provider = provider,
                current = provider.id == state.provider,
                probe = diagnostics[provider.id],
                stat = state.speeds[provider.id],
                fastest = provider.id == fastestId,
                onSwitchProvider = onSwitchProvider,
            )
        } }

        if (more.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(SoftShape)
                    .clickable { showMore = !showMore }
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("More servers", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    if (!showMore) Text("${more.size} additional routes", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                }
                Icon(
                    if (showMore) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (showMore) "Hide additional servers" else "Show additional servers",
                    tint = TextMuted,
                )
            }
            if (showMore) Column(Modifier.selectableGroup()) { more.forEach { provider ->
                ProviderChoice(
                    provider = provider,
                    current = provider.id == state.provider,
                    probe = diagnostics[provider.id],
                    stat = state.speeds[provider.id],
                    fastest = provider.id == fastestId,
                    onSwitchProvider = onSwitchProvider,
                )
            } }
        }

        Spacer(Modifier.height(14.dp))
        FilledTonalButton(
            onClick = onTestTitle,
            enabled = state.item != null && !state.waitingForNetwork,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Test real playback for this title")
        }
        Spacer(Modifier.height(2.dp))
        Text(
            "Opens Server lab and measures decoded playback, not just page responses.",
            style = MaterialTheme.typography.labelMedium,
            color = TextMuted,
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = Hairline)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onRetry) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = TextMuted, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("Reload", color = TextMuted)
            }
            TextButton(onClick = onOpenExternal, enabled = state.url.isNotBlank()) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = TextMuted, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("Open in browser", color = TextMuted)
            }
        }

        if (state.diagnostics.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Page checks only confirm the server responded; they don’t test playback. The playback test above, or Server lab in Settings, measures decoded video.",
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun TrackColumn(
    title: String,
    providers: List<StreamProvider>,
    extra: Int,
    selected: String?,
    statFor: (String) -> ProviderStat?,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.clip(SoftShape).border(1.dp, Hairline, SoftShape).padding(vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = TextPrimary, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text("${providers.size + extra}", color = TextMuted, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(4.dp))
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        ) {
            items(providers, key = { it.id }) { provider ->
                val isSelected = provider.id == selected
                val measured = statFor(provider.id)
                    ?.takeIf { it.consecutiveBad == 0 && it.ok > 0 && it.lastLatencyMs > 0 }?.lastLatencyMs
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (isSelected) Accent else Color.Transparent)
                        .selectable(isSelected, role = Role.RadioButton) { onPick(provider.id) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        provider.label,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else TextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (measured != null) {
                        Text(
                            ProviderLab.formatLatency(measured),
                            color = when {
                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                measured <= ProviderLab.FAST_MS -> Green
                                else -> TextMuted
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        if (extra > 0) Text(
            "+$extra more below",
            color = TextMuted,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ProviderChoice(
    provider: StreamProvider,
    current: Boolean,
    probe: ProbeResult?,
    stat: ProviderStat?,
    fastest: Boolean,
    onSwitchProvider: (String) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(SoftShape)
            .background(if (current) SurfaceHigh else Color.Transparent)
            .selectable(current, role = Role.RadioButton) { onSwitchProvider(provider.id) }.heightIn(min = 52.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = current, onClick = null)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(provider.label, color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                if (fastest) {
                    Spacer(Modifier.width(7.dp))
                    Text(
                        "Fastest",
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .clip(PillShape)
                            .background(Accent)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            val failedBefore = stat != null && stat.consecutiveBad > 0
            val measured = stat?.takeIf { it.consecutiveBad == 0 && it.ok > 0 && it.lastLatencyMs > 0 }?.lastLatencyMs
            val subtitle = when {
                failedBefore -> "Recent failure"
                measured != null -> "Playback started in ${ProviderLab.formatLatency(measured)}"
                probe?.reachable == true -> "Page responded in ${probe.latencyMs} ms"
                probe?.status != null -> "HTTP ${probe.status}"
                probe != null -> "No response"
                else -> null
            }
            if (subtitle != null) Text(
                subtitle,
                color = when {
                    failedBefore -> Red
                    measured != null && measured <= ProviderLab.FAST_MS -> Green
                    measured != null -> TextMuted
                    probe?.reachable == true -> Green
                    else -> Red
                },
                style = MaterialTheme.typography.labelMedium,
            )
        }
        if (current) Text("Selected", color = Petal, style = MaterialTheme.typography.labelMedium)
    }
}
