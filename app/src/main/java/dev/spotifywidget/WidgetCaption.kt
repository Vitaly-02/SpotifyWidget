package dev.spotifywidget

import android.content.Context
import android.graphics.Typeface
import android.text.Layout
import android.text.TextPaint
import android.util.TypedValue
import android.widget.RemoteViews
import kotlin.math.ceil

internal class WidgetCaption private constructor(
    val text: String,
    val requiredWidthDp: Float,
    private val tape: String,
    private val tapeWidthPx: Int,
    private val slow: Boolean,
) {
    fun marquee(context: Context): RemoteViews {
        val layout = if (slow) R.layout.widget_marquee_slow else R.layout.widget_marquee
        return RemoteViews(context.packageName, layout).apply {
            setTextViewText(R.id.marquee_line, tape)
            setViewLayoutWidth(R.id.marquee_line, tapeWidthPx.toFloat(), TypedValue.COMPLEX_UNIT_PX)
            // The automatic flip waits one interval on attach. Start the first pass now.
            setDisplayedChild(R.id.marquee_flipper, 0)
        }
    }

    companion object {
        fun measure(context: Context, text: String): WidgetCaption {
            val resources = context.resources
            val caption = text.lineSequence().joinToString(" ")
            val paint = TextPaint().apply {
                textSize = resources.getDimension(R.dimen.widget_caption_size)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val density = resources.displayMetrics.density
            val paddingPx = resources.getDimensionPixelSize(R.dimen.widget_inner_padding) * 2
            val widthPx = ceil(Layout.getDesiredWidth(caption, paint)).toInt()
            val strip = caption + "\u00a0".repeat(6)
            val tape = strip + strip
            val tapeWidth = ceil(Layout.getDesiredWidth(tape, paint)).toInt()
            // Each flip moves by one copy of the text, making the loop continuous.
            return WidgetCaption(
                caption, (widthPx + paddingPx) / density,
                tape, tapeWidth, tapeWidth / (2 * density) > 450,
            )
        }
    }
}
