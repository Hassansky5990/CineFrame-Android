package com.cineframe.app.ui.lab

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cineframe.app.data.LabCategory
import com.cineframe.app.data.LabOutcome
import com.cineframe.app.data.LabReport
import com.cineframe.app.data.LabResult
import com.cineframe.app.data.LabScope
import com.cineframe.app.data.LabStore
import com.cineframe.app.data.LabTarget
import com.cineframe.app.data.LibraryStore
import com.cineframe.app.data.ProviderLab
import com.cineframe.app.data.Providers
import com.cineframe.app.ui.components.ProgramHeader
import com.cineframe.app.ui.theme.Accent
import com.cineframe.app.ui.theme.CanvasColor
import com.cineframe.app.ui.theme.CardShape
import com.cineframe.app.ui.theme.Green
import com.cineframe.app.ui.theme.Hairline
import com.cineframe.app.ui.theme.Panel
import com.cineframe.app.ui.theme.PillShape
import com.cineframe.app.ui.theme.Red
import com.cineframe.app.ui.theme.SoftShape
import com.cineframe.app.ui.theme.SurfaceHigh
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Settings → Server lab. Measures which embed actually starts decoded video
 * on this device, per category or for the title playing right now, and feeds
 * the results into playback order.
 */
@Composable
internal fun ServerLabScreen(
    reports: List<LabReport>,
    online: Boolean,
    library: LibraryStore,
    store: LabStore,
    titleTarget: LabTarget? = null,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val runner = remember { LabRunner(library, store) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(runner, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) runner.stop()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runner.release()
        }
    }
    LaunchedEffect(store) { store.refresh() }

    val state = runner.state
    val byCategory = remember(reports) { reports.associateBy { it.category } }

    Column(
        Modifier
            .fillMaxSize()
            .background(CanvasColor)
            .statusBarsPadding(),
    ) {
        ProgramHeader(
            title = "Server lab",
            caption = "Real playback, measured on this device",
            onBack = onBack,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            if (state.running) {
                PreviewCard(runner = runner, state = state, onStop = runner::stop)
                Spacer(Modifier.height(12.dp))
            } else {
                Text(
                    "Each run opens a real player, one server at a time. A server counts only when decoded frames " +
                        "and the playhead both advance, not when its page merely loads. Quick checks the current top " +
                        "six; full checks every applicable server. Dub runs only test servers that can change tracks. " +
                        "Results save when the run finishes and reorder that category.",
                    color = TextMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
            }

            if (!online) {
                Notice("Connect to the internet to run a server test.")
                Spacer(Modifier.height(12.dp))
            }
            if (!state.running && state.notice != null) {
                Notice(state.notice)
                Spacer(Modifier.height(12.dp))
            }

            if (titleTarget != null) {
                TitleCard(
                    target = titleTarget,
                    state = state,
                    enabled = online && !state.running,
                    onRun = { scope -> runner.start(context, titleTarget, scope) },
                )
                Spacer(Modifier.height(12.dp))
            }

            FastestNowCard(byCategory)
            Spacer(Modifier.height(12.dp))

            LabCategory.entries.forEach { category ->
                CategoryCard(
                    category = category,
                    report = byCategory[category],
                    enabled = online && !state.running,
                    onRun = { scope -> runner.start(context, LabTarget.of(category), scope) },
                )
                Spacer(Modifier.height(12.dp))
            }

            Text(
                "Runs are sequential so one player cannot slow down another. Keep this screen open; leaving stops the run without saving.",
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun PreviewCard(runner: LabRunner, state: LabRunState, onStop: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Panel)
            .border(1.dp, Hairline, CardShape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${state.scope.label} check · ${state.target?.label ?: "Server lab"}",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    "Testing ${state.providerLabel}",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Text(
                "${state.serverNumber} of ${state.total}",
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(SoftShape)
                .background(Color.Black),
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    FrameLayout(context).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        runner.webView?.let { view ->
                            (view.parent as? ViewGroup)?.removeView(view)
                            addView(
                                view,
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                ),
                            )
                        }
                    }
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { state.progress },
            modifier = Modifier.fillMaxWidth(),
            color = Accent,
            trackColor = SurfaceHigh,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Fast ≤ 5 s · slow ≤ 12 s",
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onStop) { Text("Stop", color = TextMuted) }
        }
    }
}

@Composable
private fun Notice(text: String) {
    Text(
        text,
        Modifier
            .fillMaxWidth()
            .clip(SoftShape)
            .background(SurfaceHigh)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        color = TextPrimary,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun FastestNowCard(byCategory: Map<LabCategory, LabReport>) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Panel)
            .border(1.dp, Hairline, CardShape)
            .padding(16.dp),
    ) {
        Text("Fastest right now", color = TextPrimary, style = MaterialTheme.typography.titleLarge)
        Text(
            "Latest confirmed playback per category on this device.",
            color = TextMuted,
            style = MaterialTheme.typography.labelMedium,
        )
        Spacer(Modifier.height(8.dp))
        LabCategory.entries.forEach { category ->
            val report = byCategory[category]
            val fastest = report?.fastest()
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    category.label,
                    Modifier.weight(1f),
                    color = TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    when {
                        report == null -> "Not tested"
                        fastest == null -> "No playback"
                        else -> "${Providers.byId(fastest.provider).label} · ${ProviderLab.formatLatency(fastest.latencyMs)}"
                    },
                    color = if (fastest != null) Green else TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        if (byCategory.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Run a category below to measure it.",
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun TitleCard(
    target: LabTarget,
    state: LabRunState,
    enabled: Boolean,
    onRun: (LabScope) -> Unit,
) {
    val board = state.board?.takeIf { it.key == target.key }
    val fullCount = remember(target) { ProviderLab.plan(target).size }
    val quickCount = minOf(ProviderLab.QUICK_COUNT, fullCount)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Panel)
            .border(1.dp, Hairline, CardShape)
            .padding(16.dp),
    ) {
        Text("This title", color = TextMuted, style = MaterialTheme.typography.labelMedium)
        Text(target.label, color = TextPrimary, style = MaterialTheme.typography.titleLarge)
        Text(
            (if (target.item.isTv) "Season ${target.season} · Episode ${target.episode}" else "Film") +
                " · ${target.audio.label}",
            color = TextMuted,
            style = MaterialTheme.typography.labelMedium,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Measures real playback for this exact title. Results update provider order for this kind of title but are not saved as a category report.",
            color = TextMuted,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onRun(LabScope.Quick) },
                enabled = enabled,
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text("Quick · top $quickCount", fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { onRun(LabScope.Full) }, enabled = enabled) {
                Text("Full · all $fullCount", color = TextMuted)
            }
        }
        if (board != null) {
            Spacer(Modifier.height(8.dp))
            val fastest = board.fastest()
            Text(
                if (fastest == null) "No server confirmed playback for this title."
                else "Fastest: ${Providers.byId(fastest.provider).label} · ${ProviderLab.formatLatency(fastest.latencyMs)}",
                color = TextPrimary,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                resultSummary(board.results),
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                "Tested ${testedAt(board.checkedAt)}",
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(4.dp))
            board.ranked().take(8).forEachIndexed { position, result -> ResultRow(position + 1, result) }
            if (board.results.size > 8) {
                Text(
                    "Showing the top 8 of ${board.results.size}.",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: LabCategory,
    report: LabReport?,
    enabled: Boolean,
    onRun: (LabScope) -> Unit,
) {
    var expanded by remember(category, report?.checkedAt) { mutableStateOf(false) }
    val fullCount = remember(category) { ProviderLab.plan(category).size }
    val quickCount = minOf(ProviderLab.QUICK_COUNT, fullCount)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Panel)
            .border(1.dp, Hairline, CardShape)
            .padding(16.dp),
    ) {
        Text(category.label, color = TextPrimary, style = MaterialTheme.typography.titleLarge)
        Text(
            sampleTitle(category),
            color = TextMuted,
            style = MaterialTheme.typography.labelMedium,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onRun(LabScope.Quick) },
                enabled = enabled,
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(if (report == null) "Quick run" else "Quick again", fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { onRun(LabScope.Full) }, enabled = enabled) {
                Text("Full · all $fullCount", color = TextMuted)
            }
        }
        Spacer(Modifier.height(10.dp))

        if (report == null) {
            Text(
                "Not tested yet. Quick checks the current top $quickCount; full checks all $fullCount.",
                color = TextMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            val fastest = report.fastest()
            if (fastest == null) {
                Text(
                    "No server confirmed playback for this title.",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
            } else {
                Text(
                    "Fastest: ${Providers.byId(fastest.provider).label} · ${ProviderLab.formatLatency(fastest.latencyMs)}",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "${report.scope.label} check · ${report.results.size} servers · ${resultSummary(report.results)}",
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Tested ${testedAt(report.checkedAt)}",
                color = TextMuted,
                style = MaterialTheme.typography.labelMedium,
            )

            if (report.results.size > 6) {
                Spacer(Modifier.height(4.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(SoftShape)
                        .clickable(role = Role.Button) { expanded = !expanded }
                        .heightIn(min = 44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (expanded) "Hide full results" else "Show all ${report.results.size} results",
                        Modifier.weight(1f),
                        color = TextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Icon(
                        if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = TextMuted,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            val shown = if (expanded) report.ranked() else report.ranked().take(6)
            shown.forEachIndexed { position, result ->
                ResultRow(position + 1, result)
            }
        }
    }
}

@Composable
private fun ResultRow(rank: Int, result: LabResult) {
    val provider = remember(result.provider) { Providers.byId(result.provider) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$rank",
            Modifier.width(24.dp),
            color = TextMuted,
            style = MaterialTheme.typography.labelMedium,
        )
        Text(
            provider.label,
            Modifier.weight(1f),
            color = TextPrimary,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            outcomeLabel(result),
            color = when (result.outcome) {
                LabOutcome.Fast, LabOutcome.Slow -> Green
                LabOutcome.Unreachable -> Red
                LabOutcome.NoPlayback -> TextMuted
            },
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

private fun outcomeLabel(result: LabResult): String = when (result.outcome) {
    LabOutcome.Fast -> "Fast · ${ProviderLab.formatLatency(result.latencyMs)}"
    LabOutcome.Slow -> "Slow · ${ProviderLab.formatLatency(result.latencyMs)}"
    LabOutcome.NoPlayback -> "No playback"
    LabOutcome.Unreachable -> "Couldn't load"
}

private fun sampleTitle(category: LabCategory): String =
    if (category.item.isTv) "${category.item.title} · S${category.season} E${category.episode}"
    else category.item.title

private fun resultSummary(results: List<LabResult>): String {
    val noPlayback = results.count { it.outcome == LabOutcome.NoPlayback }
    val unreachable = results.count { it.outcome == LabOutcome.Unreachable }
    val fast = results.count { it.outcome == LabOutcome.Fast }
    val slow = results.count { it.outcome == LabOutcome.Slow }
    return "$fast fast · $slow slow · $noPlayback no playback · $unreachable couldn't load"
}

private fun testedAt(checkedAt: Long): String =
    SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(Date(checkedAt))
