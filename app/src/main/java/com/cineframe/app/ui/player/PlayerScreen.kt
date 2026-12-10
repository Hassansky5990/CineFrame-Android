package com.cineframe.app.ui.player

import android.annotation.SuppressLint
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
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.cineframe.app.data.ProbeResult
import com.cineframe.app.data.Providers
import com.cineframe.app.ui.theme.Black
import com.cineframe.app.ui.theme.Green
import com.cineframe.app.ui.theme.Red
import com.cineframe.app.ui.theme.Surface
import com.cineframe.app.ui.theme.SurfaceHigh
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PlayerScreen(
    state: PlayerState,
    onBack: () -> Unit,
    onPageStarted: () -> Unit,
    onPageFinished: () -> Unit,
    onWebError: () -> Unit,
    onProgress: (Int, Int) -> Unit,
    onHeartbeat: () -> Unit,
    onPlaybackEnded: () -> Unit,
    onRetry: () -> Unit,
    onOpenProviderSheet: () -> Unit,
    onCloseProviderSheet: () -> Unit,
    onSwitchProvider: (String) -> Unit,
    onRunDiagnostics: () -> Unit,
    onNextEpisode: () -> Unit,
    onPreviousEpisode: () -> Unit,
    onSaveProgress: () -> Unit,
) {
    val context = LocalContext.current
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

    BackHandler {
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
        val window = (context as? android.app.Activity)?.window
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
                val window = (context as? android.app.Activity)?.window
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
                    webView?.onPause()
                }
                Lifecycle.Event.ON_RESUME -> webView?.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            exitFullscreen()
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Black)
    ) {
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
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.setSupportMultipleWindows(false)
                    settings.cacheMode = WebSettings.LOAD_DEFAULT
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun post(seconds: Int, duration: Int) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                onProgress(seconds, duration)
                            }
                        }

                        @JavascriptInterface
                        fun alive(duration: Int) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                onHeartbeat()
                            }
                        }

                        @JavascriptInterface
                        fun ended() {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                onPlaybackEnded()
                            }
                        }
                    }, "CFBridge")

                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            onPageStarted()
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            onPageFinished()
                            view?.evaluateJavascript(PROGRESS_JS, null)
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true) onWebError()
                        }

                        override fun onReceivedSslError(
                            view: WebView?,
                            handler: android.webkit.SslErrorHandler?,
                            error: android.net.http.SslError?,
                        ) {
                            handler?.cancel()
                            onWebError()
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?,
                        ): Boolean {
                            val uri = request?.url ?: return false
                            val scheme = uri.scheme ?: return false
                            return when (scheme) {
                                "http", "https" -> false
                                "intent" -> {
                                    runCatching {
                                        context.startActivity(Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME))
                                    }
                                    true
                                }
                                else -> {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    true
                                }
                            }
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
                            if (request != null) request.grant(request.resources)
                        }
                    }

                    webView = this
                }
            },
            update = { },
        )

        LaunchedEffect(state.url) {
            if (state.url.isNotBlank() && webView?.url != state.url) {
                webView?.loadUrl(state.url)
            }
        }
        LaunchedEffect(state.reloadToken) {
            if (state.reloadToken > 0) webView?.reload()
        }

        if (customView == null) {
            TopBar(
                title = state.title.ifBlank { "Player" },
                subtitle = buildString {
                    if (state.seasons.isNotEmpty()) append("S${state.season} E${state.episode}  ·  ")
                    append(state.providerLabel)
                },
                onBack = {
                    onSaveProgress()
                    onBack()
                },
                onTune = onOpenProviderSheet,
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

        if (state.allFailed || (state.error != null && state.url.isBlank())) {
            Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(28.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Surface)
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Red, modifier = Modifier.size(34.dp))
                Spacer(Modifier.height(10.dp))
                Text("No server responded", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text(
                    state.error ?: "The embed services are unreachable right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Black),
                        shape = RoundedCornerShape(50),
                    ) { Text("Retry", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(state.url))) }
                    }) { Text("Open in browser", color = TextMuted) }
                }
            }
        }

        state.message?.let { message ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 30.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xE61F1F26))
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

        if (state.providerSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = onCloseProviderSheet,
                sheetState = sheetState,
                containerColor = Surface,
            ) {
                PlayerSheet(
                    state = state,
                    onSwitchProvider = onSwitchProvider,
                    onRunDiagnostics = onRunDiagnostics,
                    onNextEpisode = onNextEpisode,
                    onPreviousEpisode = onPreviousEpisode,
                    onRetry = onRetry,
                    onOpenExternal = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(state.url))) } },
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
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.86f), Color.Black.copy(alpha = 0.35f), Color.Transparent)
                )
            )
            .statusBarsPadding()
            .padding(start = 4.dp, end = 8.dp, top = 2.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = TextPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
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
    onRunDiagnostics: () -> Unit,
    onNextEpisode: () -> Unit,
    onPreviousEpisode: () -> Unit,
    onRetry: () -> Unit,
    onOpenExternal: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
    ) {
        Text("Playback", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            "Switch servers if one is slow, or run a live check from this device.",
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
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous episode", tint = Color.White)
                    }
                    Text(
                        "S${state.season} · E${state.episode}",
                        color = TextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    IconButton(onClick = onNextEpisode) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next episode", tint = Color.White)
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Servers", style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f))
            TextButton(onClick = onRunDiagnostics, enabled = !state.diagnosticsRunning) {
                Text(if (state.diagnosticsRunning) "Checking…" else "Run network check", color = TextMuted)
            }
        }

        val diagnostics: Map<String, ProbeResult> = state.diagnostics?.associate { it.provider to it } ?: emptyMap()

        Providers.allProviders().forEach { provider ->
            val current = provider.id == state.provider
            val probe = diagnostics[provider.id]
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (current) SurfaceHigh else Color.Transparent)
                    .clickable { onSwitchProvider(provider.id) }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                probe == null -> TextMuted.copy(alpha = 0.4f)
                                probe.reachable -> Green
                                else -> Red
                            }
                        )
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    provider.label,
                    color = if (current) TextPrimary else TextMuted,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                if (probe != null) {
                    Text(
                        if (probe.reachable) "${probe.latencyMs} ms" else "unreachable",
                        color = if (probe.reachable) TextMuted else Red,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                if (current) {
                    Icon(Icons.Rounded.Check, contentDescription = "Current server", tint = Green, modifier = Modifier.size(18.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onRetry) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = TextMuted, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("Reload", color = TextMuted)
            }
            TextButton(onClick = onOpenExternal) {
                Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = TextMuted, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("Open in browser", color = TextMuted)
            }
        }

        if (state.diagnostics != null && state.diagnostics.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Latency is measured from your network, so it reflects what you'd actually get. Servers that fail are moved down the ladder automatically.",
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted.copy(alpha = 0.8f),
            )
        }
    }
}

private const val PROGRESS_JS = """
(function(){
  if (window.__cfProbe) return; window.__cfProbe = true;
  var last = -1;
  setInterval(function(){
    try {
      var v = document.querySelector('video');
      if (!v) {
        var frames = document.querySelectorAll('iframe');
        for (var i=0;i<frames.length;i++){
          try { var d=frames[i].contentDocument; if(d){ var x=d.querySelector('video'); if(x){ v=x; break; } } } catch(e){}
        }
      }
      if (v && v.currentTime > 0 && Math.abs(v.currentTime - last) > 3) {
        last = v.currentTime;
        CFBridge.post(Math.floor(v.currentTime), Math.floor(v.duration || 0));
      }
      if (v && v.readyState >= 1 && !v.__cfAlive) {
        v.__cfAlive = true;
        try { CFBridge.alive(Math.floor(v.duration || 0)); } catch(e){}
      }
      if (v && !v.__cfTagged) {
        v.__cfTagged = true;
        v.addEventListener('ended', function(){ try { CFBridge.ended(); } catch(e){} });
      }
    } catch(e){}
  }, 8000);
})();
"""
