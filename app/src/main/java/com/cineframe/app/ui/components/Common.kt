package com.cineframe.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cineframe.app.ui.theme.Gold
import com.cineframe.app.ui.theme.Hairline
import com.cineframe.app.ui.theme.Red
import com.cineframe.app.ui.theme.SurfaceHigh
import com.cineframe.app.ui.theme.Accent
import com.cineframe.app.ui.theme.CardShape
import com.cineframe.app.ui.theme.Panel
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary
import kotlin.math.roundToInt

@Composable
fun PlaceholderBlock(modifier: Modifier = Modifier, corner: Int = 8) {
    val transition = rememberInfiniteTransition(label = "placeholder")
    val alpha by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "placeholder-alpha",
    )
    val base = SurfaceHigh
    Box(
        modifier.drawBehind {
            // A captured color plus a draw-phase alpha: the pulse repaints the
            // block without recomposing the loading screen around it.
            drawRoundRect(color = base.copy(alpha = alpha), cornerRadius = CornerRadius(corner.dp.toPx()))
        },
    )
}

@Composable
fun RatingPill(score: Double, modifier: Modifier = Modifier, color: Color = Gold) {
    if (!score.isFinite() || score <= 0) return
    val tenths = (score.coerceIn(0.0, 10.0) * 10).roundToInt()
    val value = "${tenths / 10}.${tenths % 10}"
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = "TMDB rating: $value out of 10" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            Icons.Rounded.Star,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = value,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = TextMuted)
            }
        }
        action?.invoke()
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: @Composable (() -> Unit)? = null,
    action: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .background(Panel, CardShape)
            .border(1.dp, Hairline, CardShape)
            .padding(22.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        icon?.invoke() ?: FrameMark(Modifier.size(38.dp), Accent)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Spacer(Modifier.height(6.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        action?.invoke()
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    EmptyState("Couldn’t load this section", message, modifier,
        icon = { Icon(Icons.Rounded.ErrorOutline, null, tint = Red, modifier = Modifier.size(32.dp)) },
        action = { TextButton(onClick = onRetry) { Text("Try again") } })
}

@Composable
fun PosterGridPlaceholder(rows: Int = 2, columns: Int = 3) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(columns) {
                    Column(Modifier.weight(1f)) {
                        PlaceholderBlock(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f),
                        )
                        Spacer(Modifier.height(8.dp))
                        PlaceholderBlock(Modifier.fillMaxWidth(0.8f).height(12.dp), corner = 6)
                        Spacer(Modifier.height(5.dp))
                        PlaceholderBlock(Modifier.fillMaxWidth(0.45f).height(10.dp), corner = 6)
                    }
                }
            }
        }
    }
}

@Composable
fun ShelfPlaceholder() {
    Column {
        PlaceholderBlock(
            Modifier
                .padding(start = 20.dp, top = 12.dp)
                .width(150.dp)
                .height(20.dp),
            corner = 6,
        )
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(3) {
                PlaceholderBlock(
                    Modifier
                        .width(116.dp)
                        .height(174.dp)
                )
            }
        }
    }
}
