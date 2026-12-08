package dev.spotifywidget

import android.content.Context
import android.content.res.Resources
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

internal object SystemPalette {
    fun accentResource(context: Context): Int = selectAccentResource(
        candidates = listOf(android.R.color.system_accent1_400, android.R.color.system_accent1_300),
        fallback = R.color.accent,
        card = context.getColor(R.color.surface),
        onAccent = context.getColor(R.color.text_on_accent),
        read = { resource ->
            try {
                context.getColor(resource)
            } catch (_: Resources.NotFoundException) {
                null
            }
        },
    )

    // The accent is used as text on the dark widget and as the play button fill.
    fun selectAccentResource(
        candidates: List<Int>,
        fallback: Int,
        card: Int,
        onAccent: Int,
        read: (Int) -> Int?,
    ): Int = candidates.firstOrNull { resource ->
        val color = read(resource) ?: return@firstOrNull false
        color ushr 24 == 255 && contrast(color, card) >= 4.5 && contrast(color, onAccent) >= 4.5
    } ?: fallback

    private fun contrast(first: Int, second: Int): Double {
        val a = luminance(first) + .05
        val b = luminance(second) + .05
        return max(a, b) / min(a, b)
    }

    private fun luminance(color: Int): Double {
        fun linear(shift: Int): Double {
            val channel = ((color ushr shift) and 255) / 255.0
            return if (channel <= .04045) channel / 12.92 else ((channel + .055) / 1.055).pow(2.4)
        }
        return .2126 * linear(16) + .7152 * linear(8) + .0722 * linear(0)
    }
}
