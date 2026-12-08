package dev.spotifywidget

import org.junit.Assert.assertEquals
import org.junit.Test

class SystemPaletteTest {
    private val card = 0xff141819.toInt()
    private val onAccent = 0xff10221a.toInt()

    @Test
    fun firstReadableSystemAccentWins() {
        val colors = mapOf(1 to 0xff9b572a.toInt(), 2 to 0xffe6a980.toInt(), 3 to 0xffa4daf5.toInt())
        assertEquals(2, SystemPalette.selectAccentResource(listOf(1, 2, 3), 4, card, onAccent, colors::get))
    }

    @Test
    fun missingOrTransparentColorsUseTheSpotifyFallback() {
        val colors = mapOf(2 to 0x801ed760.toInt())
        assertEquals(3, SystemPalette.selectAccentResource(listOf(1, 2), 3, card, onAccent, colors::get))
    }
}
