package com.cineframe.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingContrastTest {
    private fun readable(foreground: Color, background: Color) {
        val fg = foreground.luminance()
        val bg = background.luminance()
        val ratio = (maxOf(fg, bg) + .05f) / (minOf(fg, bg) + .05f)
        assertTrue("$foreground on $background: $ratio:1", ratio >= 4.5f)
    }

    @Test fun `captions controls and errors stay legible in catalog and player`() {
        for (scheme in listOf(CatalogColors, AuditoriumColors)) {
            readable(scheme.onPrimary, scheme.primary)
            readable(scheme.onTertiary, scheme.tertiary)
            for (stock in listOf(scheme.background, scheme.surface, scheme.surfaceVariant)) {
                readable(scheme.onSurface, stock)
                readable(scheme.onSurfaceVariant, stock)
                readable(scheme.primary, stock)
                readable(scheme.error, stock)
                readable(scheme.tertiary, stock)
            }
        }
    }

    @Test fun `ticket type and collection lettering retain normal text contrast`() {
        readable(Enamel, Velvet)
        readable(Petal, Velvet)
        readable(Gold, Paper)
        com.cineframe.app.ui.components.CollectionPrint.entries.forEach { readable(it.ink, it.stock) }
    }
}
