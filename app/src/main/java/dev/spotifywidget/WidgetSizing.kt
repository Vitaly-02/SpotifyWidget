package dev.spotifywidget

import kotlin.math.max
import kotlin.math.min

internal enum class WidgetLayout { FULL_ROW, SIDE, PORTRAIT }

internal data class WidgetSizing(val layout: WidgetLayout, val artworkDp: Float) {
    companion object {
        fun forSize(width: Float, height: Float): WidgetSizing {
            // Reserve 48 dp for controls, 10 dp for outer padding on each edge,
            // and enough width (or height) for two title lines and the artist.
            val rowArt = min(height - 72f, width - 30f - max(80f, width * .34f))
            val sideArt = min(height - 20f, width - 30f - 150f)
            val portraitArt = min(width - 20f, height - 138f)

            return when {
                height >= 240f && portraitArt >= max(rowArt, sideArt) ->
                    WidgetSizing(WidgetLayout.PORTRAIT, portraitArt)
                height >= 150f && sideArt >= rowArt + 12f ->
                    WidgetSizing(WidgetLayout.SIDE, sideArt)
                else -> WidgetSizing(WidgetLayout.FULL_ROW, rowArt.coerceAtLeast(0f))
            }
        }
    }
}
