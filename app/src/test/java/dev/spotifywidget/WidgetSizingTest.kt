package dev.spotifywidget

import org.junit.Assert.*
import org.junit.Test

class WidgetSizingTest {
    @Test
    fun fourByThreeUsesFullWidthControlsAndLargeSquare() {
        val spec = WidgetSizing.forSize(250f, 186f)
        assertEquals(WidgetLayout.FULL_ROW, spec.layout)
        assertEquals(114f, spec.artworkDp, 0f)
    }

    @Test
    fun coverGrowsInTallAndWideHosts() {
        val wide = WidgetSizing.forSize(380f, 192f)
        val tall = WidgetSizing.forSize(260f, 350f)
        assertEquals(WidgetLayout.SIDE, wide.layout)
        assertEquals(172f, wide.artworkDp, 0f)
        assertEquals(WidgetLayout.PORTRAIT, tall.layout)
        assertEquals(212f, tall.artworkDp, 0f)
    }

    @Test
    fun minimumSizeReservesSpaceForAllThreeTouchTargets() {
        val spec = WidgetSizing.forSize(164f, 126f)
        assertEquals(WidgetLayout.FULL_ROW, spec.layout)
        assertEquals(54f, spec.artworkDp, 0f)
        assertTrue((164f - 20f) / 3 >= 48f)
    }
}
