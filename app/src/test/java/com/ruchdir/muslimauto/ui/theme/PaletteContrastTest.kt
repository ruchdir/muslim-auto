package com.ruchdir.muslimauto.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Test

/** WCAG 2.1 AA: in both themes every text colour reads on every surface it can sit on. */
class PaletteContrastTest {

    @Test
    fun textReadsOnEverySurfaceInBothThemes() {
        val faint = mutableListOf<String>()
        for ((theme, palette) in listOf("dark" to DarkPalette, "light" to LightPalette)) {
            val surfaces = mapOf(
                "canvas" to palette.canvas,
                "surfaceBase" to palette.surfaceBase,
                "surfaceElevated" to palette.surfaceElevated,
                "surfaceInteractive" to palette.surfaceInteractive
            )
            val inks = mapOf(
                "textPrimary" to palette.textPrimary,
                "textItem" to palette.textItem,
                "textSecondary" to palette.textSecondary,
                "textFaint" to palette.textFaint,
                "accent" to palette.accent,
                "statusGreen" to palette.statusGreen,
                "statusAmber" to palette.statusAmber,
                "statusRed" to palette.statusRed,
                "gold" to palette.gold
            )
            for ((inkName, ink) in inks) for ((surfaceName, surface) in surfaces) {
                val ratio = contrast(ink, surface)
                if (ratio < 4.5f) faint += "$theme $inkName on $surfaceName %.2f".format(ratio)
            }
            val onAccent = contrast(palette.onAccent, palette.accent)
            if (onAccent < 4.5f) faint += "$theme onAccent %.2f".format(onAccent)
        }
        assertEquals(emptyList<String>(), faint)
    }

    private fun contrast(a: Color, b: Color): Float {
        val (x, y) = a.luminance() to b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
}
