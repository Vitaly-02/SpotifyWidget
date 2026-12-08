package dev.spotifywidget

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.MediaMetadata
import android.net.Uri
import java.io.IOException
import kotlin.math.min
import kotlin.math.roundToInt

/** Volatile album art supplied by the session. HTTP(S) covers are intentionally not fetched. */
internal class Artwork private constructor(private val bitmap: Bitmap?, private val uri: Uri?) {
    fun load(context: Context): Bitmap? =
        safely { bitmap?.let(::square) } ?: safely { uri?.let { decode(context, it) }?.let(::square) }

    private fun decode(context: Context, uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val size = info.size
            val factor = min(1f, MAX_EDGE.toFloat() / maxOf(size.width, size.height))
            decoder.setTargetSize(
                (size.width * factor).roundToInt().coerceAtLeast(1),
                (size.height * factor).roundToInt().coerceAtLeast(1),
            )
        }
    }

    private fun square(source: Bitmap): Bitmap {
        val edge = min(source.width, source.height)
        val scale = min(1f, MAX_EDGE.toFloat() / edge)
        val cropped = Bitmap.createBitmap(
            source, (source.width - edge) / 2, (source.height - edge) / 2, edge, edge,
            Matrix().apply { setScale(scale, scale) }, true,
        )
        // Keep the RemoteViews payload bounded and compatible with every host.
        return if (cropped.config == Bitmap.Config.ARGB_8888) cropped
        else cropped.copy(Bitmap.Config.ARGB_8888, false) ?: error("No software artwork")
    }

    private fun safely(block: () -> Bitmap?): Bitmap? = try {
        block()
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        // A provider can revoke a URI grant or return invalid artwork at any time.
        null
    }

    companion object {
        private const val MAX_EDGE = 512

        fun from(metadata: MediaMetadata): Artwork? {
            val bitmap = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            val uri = sequenceOf(
                MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
                MediaMetadata.METADATA_KEY_ART_URI,
                MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI,
            ).mapNotNull { metadata.getString(it)?.let(Uri::parse) }
                .firstOrNull { it.scheme == ContentResolver.SCHEME_CONTENT }
            return if (bitmap == null && uri == null) null else Artwork(bitmap, uri)
        }
    }
}
