package com.cineframe.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

val CardShape = RoundedCornerShape(16.dp)
val SoftShape = RoundedCornerShape(12.dp)
val SmallShape = RoundedCornerShape(8.dp)
val PillShape = RoundedCornerShape(50.dp)
val TinyShape = RoundedCornerShape(2.dp)

/** The two punch marks sit on the same seam as the detachable action strip. */
internal class AdmissionShape(private val footerHeightPx: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val r = with(density) { 16.dp.toPx() }.coerceAtMost(minOf(w, h) / 4f)
        val bite = r * 0.48f
        val seam = (h - footerHeightPx).coerceIn(r + bite, h - r - bite)
        return Outline.Generic(Path().apply {
            moveTo(r, 0f); lineTo(w - r, 0f); quadraticBezierTo(w, 0f, w, r)
            lineTo(w, seam - bite); cubicTo(w - bite * 1.36f, seam - bite, w - bite * 1.36f, seam + bite, w, seam + bite)
            lineTo(w, h - r); quadraticBezierTo(w, h, w - r, h)
            lineTo(r, h); quadraticBezierTo(0f, h, 0f, h - r)
            lineTo(0f, seam + bite); cubicTo(bite * 1.36f, seam + bite, bite * 1.36f, seam - bite, 0f, seam - bite)
            lineTo(0f, r); quadraticBezierTo(0f, 0f, r, 0f); close()
        })
    }
}
