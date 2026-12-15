package com.cineframe.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cineframe.app.ui.components.FrameMark
import com.cineframe.app.ui.theme.AdmissionShape
import com.cineframe.app.ui.theme.Enamel
import com.cineframe.app.ui.theme.Paper
import com.cineframe.app.ui.theme.Petal
import com.cineframe.app.ui.theme.SoftShape
import com.cineframe.app.ui.theme.Velvet
import kotlin.math.abs
import kotlin.math.roundToInt

private val DockShape = RoundedCornerShape(20.dp)
private val IconSize = 20.dp
private val LabelGap = 6.dp
private val SidePadding = 9.dp

@Composable
internal fun CinemaTabBar(selected: MainTab, onSelect: (MainTab) -> Unit) {
    val position = animateFloatAsState(
        targetValue = selected.ordinal.toFloat(),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "Selected ticket",
    )
    // True once the ticket sits exactly on a slot. The steady state skips the
    // offscreen layer entirely; only the 220 ms slide pays for it.
    val settled by remember(position) {
        derivedStateOf { abs(position.value - position.value.roundToInt()) < 0.01f }
    }
    val labelStyle = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val widestLabel = remember(measurer, labelStyle) {
        MainTab.entries.maxOf { measurer.measure(it.label, labelStyle, softWrap = false).size.width }
    }

    Box(
        Modifier.fillMaxWidth().background(Paper)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().shadow(2.dp, DockShape)
                .background(Velvet, DockShape).padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            val slotWidth = maxWidth / MainTab.entries.size
            val inline = with(LocalDensity.current) {
                slotWidth.roundToPx() >= widestLabel + (IconSize + LabelGap + SidePadding * 2).roundToPx()
            }
            CompositionLocalProvider(LocalContentColor provides Enamel) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup().ticketPrint(position, settled)) {
                    MainTab.entries.forEach { tab ->
                        DockTab(tab, tab == selected, settled, inline, labelStyle, Modifier.weight(1f)) { onSelect(tab) }
                    }
                }
            }
        }
    }
}

@Composable
private fun DockTab(tab: MainTab, selected: Boolean, settled: Boolean, inline: Boolean, style: TextStyle, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val ink = if (selected && settled) Velvet else Enamel
    val target = modifier.fillMaxHeight().heightIn(min = 48.dp).clip(SoftShape)
        .onFocusChanged { focused = it.isFocused }
        .selectable(selected = selected, role = Role.Tab, onClick = onClick)
        .then(if (focused) Modifier.border(1.5.dp, Enamel, SoftShape) else Modifier)
        .padding(horizontal = if (inline) SidePadding else 4.dp, vertical = 4.dp)
    CompositionLocalProvider(LocalContentColor provides ink) {
        if (inline) {
            Row(target, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LabelGap, Alignment.CenterHorizontally)) {
                TabGlyph(tab, ink)
                Text(tab.label, color = ink, style = style)
            }
        } else {
            Column(target, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                TabGlyph(tab, ink)
                Text(tab.label, color = ink, style = style, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun TabGlyph(tab: MainTab, tint: Color) {
    when (tab) {
        MainTab.Discover -> FrameMark(Modifier.size(IconSize), tint)
        MainTab.Search -> Icon(Icons.Rounded.Search, null, Modifier.size(IconSize), tint = tint)
        MainTab.Library -> Icon(Icons.Rounded.BookmarkBorder, null, Modifier.size(IconSize), tint = tint)
    }
}

private fun Modifier.ticketPrint(position: State<Float>, settled: Boolean): Modifier = drawWithCache {
    val count = MainTab.entries.size
    val slot = size.width / count
    val gap = minOf(2.dp.toPx(), slot / 4f)
    val ticketSize = Size(slot - 2f * gap, size.height)
    val ticket = AdmissionShape(size.height / 2f).createOutline(ticketSize, layoutDirection, this)
    val rtl = layoutDirection == LayoutDirection.Rtl
    val bounds = Rect(Offset.Zero, size)
    val paint = Paint()
    onDrawWithContent {
        val index = position.value
        val left = (if (rtl) count - 1f - index else index) * slot + gap
        translate(left = left) { drawOutline(ticket, Petal) }
        if (settled) {
            // At rest the selected tab already draws in Velvet, so the ticket
            // can sit behind the content without an offscreen layer.
            drawContent()
        } else {
            // Mid-slide, re-ink only the glyph pixels the moving ticket covers.
            // The labels and focus targets stay in place throughout.
            val canvas = drawContext.canvas
            canvas.saveLayer(bounds, paint)
            try {
                drawContent()
                translate(left = left) { drawOutline(ticket, Velvet, blendMode = BlendMode.SrcAtop) }
            } finally {
                canvas.restore()
            }
        }
    }
}
