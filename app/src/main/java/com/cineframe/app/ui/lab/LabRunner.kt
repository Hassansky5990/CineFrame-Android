package com.cineframe.app.ui.lab

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cineframe.app.data.LabBoard
import com.cineframe.app.data.LabOutcome
import com.cineframe.app.data.LabReport
import com.cineframe.app.data.LabResult
import com.cineframe.app.data.LabScope
import com.cineframe.app.data.LabStore
import com.cineframe.app.data.LabTarget
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.PLAYBACK_PROBE_JS
import com.cineframe.app.data.ProviderLab
import com.cineframe.app.data.Providers

internal data class LabRunState(
    val running: Boolean = false,
    val target: LabTarget? = null,
    val scope: LabScope = LabScope.Full,
    val providerLabel: String = "",
    val serverNumber: Int = 0,
    val total: Int = 0,
    val notice: String? = null,
    val board: LabBoard? = null,
) {
    val progress: Float get() = if (!running || total <= 0) 0f else (serverNumber - 0.5f) / total
}

/**
 * Drives one visible WebView through every selected provider, one at a time.
 * Timing matches PlayerViewModel: the probe reports how long after load the
 * page confirmed decoded, advancing video. Incomplete runs never touch
 * provider stats.
 */
@SuppressLint("SetJavaScriptEnabled")
internal class LabRunner(
    private val library: LibraryStore,
    private val store: LabStore,
) {
    var state by mutableStateOf(LabRunState())
        private set

    var webView: WebView? = null
        private set

    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { onTimeout() }
    private var probes: List<com.cineframe.app.data.LabProbe> = emptyList()
    private var target: LabTarget? = null
    private var scope = LabScope.Full
    private var index = 0
    private var token = 0
    private var attemptStarted = 0L
    private var attemptDone = false
    private var results = mutableListOf<LabResult>()

    fun start(context: Context, target: LabTarget, scope: LabScope = LabScope.Full) {
        if (state.running) return
        this.target = target
        this.scope = scope
        val providers = if (scope == LabScope.Quick) {
            ProviderLab.quickProviders(library, target)
        } else {
            Providers.catalog
        }
        probes = ProviderLab.plan(target, providers)
        results = mutableListOf()
        index = 0
        if (probes.isEmpty()) {
            state = LabRunState(notice = "No server can play this audio track.")
            return
        }
        state = LabRunState(running = true, target = target, scope = scope, total = probes.size)
        ensureWebView(context)
        nextProbe()
    }

    fun stop() {
        if (!state.running) return
        handler.removeCallbacks(timeout)
        token++
        attemptDone = true
        resetPage()
        state = LabRunState(notice = "Run stopped. No results were saved.")
        clearRun()
    }

    fun release() {
        if (state.running) {
            handler.removeCallbacks(timeout)
            token++
            attemptDone = true
        }
        handler.removeCallbacksAndMessages(null)
        webView?.let { view ->
            (view.parent as? android.view.ViewGroup)?.removeView(view)
            view.removeJavascriptInterface("CFBridge")
            view.webViewClient = WebViewClient()
            view.destroy()
        }
        webView = null
        clearRun()
        state = LabRunState()
    }

    private fun ensureWebView(context: Context): WebView {
        webView?.let { return it }
        val view = WebView(context).apply {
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
            webChromeClient = object : WebChromeClient() {
                override fun onPermissionRequest(request: android.webkit.PermissionRequest?) {
                    request?.deny()
                }
            }
        }
        webView = view
        return view
    }

    private fun nextProbe() {
        val view = webView
        val activeTarget = target
        if (view == null || activeTarget == null) {
            finish()
            return
        }
        if (index >= probes.size) {
            finish()
            return
        }
        val probe = probes[index]
        val attempt = ++token
        attemptDone = false
        attemptStarted = SystemClock.elapsedRealtime()
        state = state.copy(
            running = true,
            target = activeTarget,
            providerLabel = probe.provider.label,
            serverNumber = index + 1,
            total = probes.size,
        )

        view.removeJavascriptInterface("CFBridge")
        view.addJavascriptInterface(bridgeFor(attempt), "CFBridge")
        view.webViewClient = clientFor(attempt)
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, ProviderLab.TIMEOUT_MS)
        view.loadUrl(probe.url)
    }

    private fun bridgeFor(attempt: Int): Bridge = Bridge(attempt)

    private inner class Bridge(private val attempt: Int) {
        @JavascriptInterface
        fun started(confirmationMs: Int) {
            handler.post { onStarted(attempt, confirmationMs) }
        }

        @JavascriptInterface
        fun post(seconds: Int, duration: Int) = Unit

        @JavascriptInterface
        fun alive() = Unit

        @JavascriptInterface
        fun ended() = Unit
    }

    private fun clientFor(attempt: Int) = object : WebViewClient() {
        override fun onPageCommitVisible(view: WebView?, url: String?) {
            if (attempt == token) view?.evaluateJavascript(PLAYBACK_PROBE_JS, null)
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            if (attempt == token) view?.evaluateJavascript(PLAYBACK_PROBE_JS, null)
        }

        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
            if (attempt == token && request?.isForMainFrame == true) {
                complete(LabOutcome.Unreachable, 0)
            }
        }

        override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, response: WebResourceResponse?) {
            if (attempt == token && request?.isForMainFrame == true && (response?.statusCode ?: 0) >= 400) {
                complete(LabOutcome.Unreachable, 0)
            }
        }

        override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
            if (attempt == token) complete(LabOutcome.Unreachable, 0)
            return true
        }

        override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
            handler?.cancel()
            if (attempt == token) complete(LabOutcome.Unreachable, 0)
        }

        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean =
            request?.url?.scheme != "https"
    }

    private fun onStarted(attempt: Int, confirmationMs: Int) {
        if (attempt != token || attemptDone || !state.running) return
        if (confirmationMs !in 0..4_000) return
        val startupMs = SystemClock.elapsedRealtime() - attemptStarted - confirmationMs
        if (startupMs <= 0) return
        complete(ProviderLab.classify(startupMs), startupMs)
    }

    private fun onTimeout() {
        if (!state.running || attemptDone) return
        complete(LabOutcome.NoPlayback, 0)
    }

    private fun complete(outcome: LabOutcome, latencyMs: Long) {
        if (attemptDone) return
        attemptDone = true
        handler.removeCallbacks(timeout)
        val probe = probes.getOrNull(index) ?: return
        results += LabResult(probe.provider.id, outcome, latencyMs.takeIf { outcome.confirmed } ?: 0)
        index += 1
        nextProbe()
    }

    private fun finish() {
        handler.removeCallbacks(timeout)
        val doneTarget = target
        val doneScope = scope
        val completeRun = doneTarget != null && results.size == probes.size && probes.isNotEmpty()
        val board = if (completeRun && doneTarget != null) {
            LabBoard(doneTarget.key, doneTarget.label, System.currentTimeMillis(), results.toList())
        } else {
            null
        }
        resetPage()
        if (completeRun && doneTarget != null && board != null) {
            ProviderLab.apply(doneTarget, results.toList(), library)
            doneTarget.category?.let { category ->
                store.save(LabReport(category, board.checkedAt, board.results, doneScope))
            }
            val what = if (doneScope == LabScope.Quick) "quick check" else "full check"
            state = LabRunState(
                notice = "Saved ${doneTarget.label} ($what). Playback order updated.",
                board = board,
            )
        } else {
            state = LabRunState()
        }
        clearRun()
    }

    private fun resetPage() {
        webView?.let { view ->
            view.stopLoading()
            view.removeJavascriptInterface("CFBridge")
            view.webViewClient = WebViewClient()
            view.loadUrl("about:blank")
        }
    }

    private fun clearRun() {
        target = null
        scope = LabScope.Full
        probes = emptyList()
        results = mutableListOf()
        index = 0
    }
}
