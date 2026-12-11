package com.cineframe.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cineframe.app.data.MediaItem
import com.cineframe.app.ui.theme.*

internal enum class CollectionPrint(val route: String, val label: String, val stock: Color, val ink: Color) {
    Film("movie", "Films", Petal, Plum),
    Series("tv", "Series", Color(0xFFD8E7DE), Color(0xFF315846)),
    Animation("anime", "Anime", Color(0xFFE4DFEF), Color(0xFF514569)),
    Chart("trending", "Trending", Color(0xFFF1E3C7), Color(0xFF684F2B));

    companion object {
        fun fromRoute(route: String) = when (route) {
            "movie", "top_movie" -> Film
            "tv", "top_tv" -> Series
            "anime" -> Animation
            else -> Chart
        }
    }
}

@Composable
internal fun CollectionTile(print: CollectionPrint, modifier: Modifier, onOpen: () -> Unit) {
    Column(modifier.clip(SoftShape).background(print.stock).clickable(role = Role.Button, onClick = onOpen)
        .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 10.dp)) {
        CollectionEmblem(print, Modifier.align(Alignment.End).size(86.dp, 56.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(print.label, Modifier.weight(1f), color = print.ink, style = MaterialTheme.typography.titleLarge)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = print.ink, modifier = Modifier.size(18.dp))
        }
    }
}

/** Four original two-color cuts: a reel, stacked screens, a cel sparkle and a rising spotlight. */
@Composable
internal fun CollectionEmblem(print: CollectionPrint, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val ink = print.ink
        val paper = print.stock
        val scale = minOf(size.width / 100f, size.height / 64f)
        withTransform({ translate((size.width - 100f * scale) / 2f, (size.height - 64f * scale) / 2f); scale(scale, scale, Offset.Zero) }) {
            when (print) {
                CollectionPrint.Film -> {
                    drawPath(Path().apply { moveTo(40f, 49f); cubicTo(49f, 64f, 73f, 42f, 90f, 53f) }, ink, style = Stroke(3f))
                    drawCircle(ink, 23f, Offset(42f, 29f))
                    listOf(Offset(42f, 16f), Offset(54f, 25f), Offset(49f, 40f), Offset(34f, 40f), Offset(30f, 25f)).forEach { drawCircle(paper, 5f, it) }
                    drawCircle(paper, 2f, Offset(42f, 29f))
                }
                CollectionPrint.Series -> {
                    for (i in 2 downTo 0) {
                        val p = Offset(12f + 9f * i, 21f - 7f * i)
                        drawRoundRect(paper, p, Size(58f, 34f), CornerRadius(4f))
                        drawRoundRect(ink, p, Size(58f, 34f), CornerRadius(4f), style = Stroke(3f))
                    }
                    drawPath(Path().apply { moveTo(36f, 30f); lineTo(50f, 38f); lineTo(36f, 46f); close() }, ink)
                }
                CollectionPrint.Animation -> {
                    fun flare(x: Float, y: Float, w: Float, h: Float) = Path().apply {
                        moveTo(x, y-h); quadraticBezierTo(x+2, y-3, x+w, y); quadraticBezierTo(x+2, y+3, x, y+h)
                        quadraticBezierTo(x-2, y+3, x-w, y); quadraticBezierTo(x-2, y-3, x, y-h); close()
                    }
                    rotate(13f, Offset(43f, 34f)) { drawPath(flare(43f, 34f, 26f, 27f), ink) }
                    drawPath(flare(76f, 16f, 10f, 12f), ink); drawCircle(ink, 2.4f, Offset(77f, 45f))
                    drawLine(ink, Offset(13f, 48f), Offset(23f, 42f), 2f)
                }
                CollectionPrint.Chart -> {
                    val lens = Offset(77f, 16f)
                    drawPath(Path().apply { moveTo(lens.x, lens.y); lineTo(35f, 56f); lineTo(13f, 42f); close() }, ink.copy(alpha = .19f))
                    drawLine(ink, Offset(13f, 42f), lens, 2f); drawLine(ink, Offset(35f, 56f), lens, 2f)
                    rotate(-42f, lens) { drawRoundRect(ink, Offset(66f, 10f), Size(23f, 12f), CornerRadius(3f)) }
                    drawOval(ink, Offset(10f, 41f), Size(28f, 12f), style = Stroke(2.5f))
                }
            }
        }
    }
}

@Composable
internal fun CatalogLine(item: MediaItem, poster: String?, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        FilmArt(poster, Modifier.size(56.dp, 82.dp).clip(SmallShape))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(item.title, color = TextPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(if (item.isTv) "Series" else "Film", item.year).joinToString(", "), color = TextMuted, style = MaterialTheme.typography.labelMedium)
            RatingPill(item.voteAverage)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = TextMuted, modifier = Modifier.size(18.dp))
    }
    HorizontalDivider(color = Hairline)
}
