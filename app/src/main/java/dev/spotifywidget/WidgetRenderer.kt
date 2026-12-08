package dev.spotifywidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews

internal sealed interface WidgetState {
    data object AccessRequired : WidgetState
    data object NoSession : WidgetState
    data class Session(
        val track: TrackText?,
        val artwork: Bitmap?,
        val controls: PlaybackControls,
    ) : WidgetState
}

internal class WidgetRenderer(private val context: Context) {
    private val manager = AppWidgetManager.getInstance(context)
    private val provider = ComponentName(context, SpotifyWidget::class.java)

    fun widgetIds(): IntArray = manager.getAppWidgetIds(provider)

    fun render(ids: IntArray, state: WidgetState) {
        val action = when (state) {
            WidgetState.AccessRequired -> settingsAction()
            WidgetState.NoSession -> spotifyAction()
            is WidgetState.Session -> null
        }
        ids.forEach { id ->
            manager.updateAppWidget(id, sizedViews(manager.getAppWidgetOptions(id), state, action))
        }
    }

    private fun sizedViews(options: Bundle, state: WidgetState, action: PendingIntent?): RemoteViews {
        val sizes = hostSizes(options).filter {
            it.width > 0 && it.height > 0 && it.width.isFinite() && it.height.isFinite()
        }.distinct().take(16) // RemoteViews accepts at most 16 size mappings.
        if (sizes.isNotEmpty()) {
            return RemoteViews(sizes.associateWith { createViews(it, state, action) })
        }

        // Some hosts (including older OEM hosts) report only the legacy size range.
        // In that range min-width/max-height describe portrait, the reverse landscape.
        val minWidth = options.positive(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val maxWidth = options.positive(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val minHeight = options.positive(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val maxHeight = options.positive(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        val portrait = SizeF(minWidth ?: maxWidth ?: 250f, maxHeight ?: minHeight ?: 186f)
        val landscape = SizeF(maxWidth ?: portrait.width, minHeight ?: portrait.height)
        return if (portrait == landscape) createViews(portrait, state, action) else {
            RemoteViews(createViews(landscape, state, action), createViews(portrait, state, action))
        }
    }

    private fun createViews(size: SizeF, state: WidgetState, action: PendingIntent?): RemoteViews {
        val sizing = WidgetSizing.forSize(size.width, size.height)
        val layout = when (sizing.layout) {
            WidgetLayout.FULL_ROW -> R.layout.widget_full_row
            WidgetLayout.SIDE -> R.layout.widget_side
            WidgetLayout.PORTRAIT -> R.layout.widget_portrait
        }
        val session = state as? WidgetState.Session
        val track = session?.track
        val controls = session?.controls ?: PlaybackControls.NONE

        return RemoteViews(context.packageName, layout).apply {
            setViewLayoutWidth(R.id.art, sizing.artworkDp, TypedValue.COMPLEX_UNIT_DIP)
            setViewLayoutHeight(R.id.art, sizing.artworkDp, TypedValue.COMPLEX_UNIT_DIP)
            setViewVisibility(R.id.art, if (sizing.artworkDp > 0) View.VISIBLE else View.GONE)
            if (session?.artwork != null) setImageViewBitmap(R.id.art, session.artwork)
            else setImageViewResource(R.id.art, R.drawable.art_placeholder)

            val isTrackVisible = session != null
            val title = track?.title ?: context.getString(
                if (track == null) R.string.spotify else R.string.unknown_title,
            )
            val artist = if (track == null) context.getString(R.string.waiting_for_track) else track.artist
            setTextViewText(R.id.track_title, title)
            setViewVisibility(R.id.track_title, if (isTrackVisible) View.VISIBLE else View.GONE)
            setTextViewText(R.id.track_artist, artist.orEmpty())
            setViewVisibility(
                R.id.track_artist, if (isTrackVisible && artist != null) View.VISIBLE else View.GONE,
            )
            setViewVisibility(R.id.widget_action, if (isTrackVisible) View.GONE else View.VISIBLE)
            if (!isTrackVisible) {
                setTextViewText(
                    R.id.widget_action,
                    context.getString(
                        if (state == WidgetState.AccessRequired) R.string.grant_access else R.string.open_spotify,
                    ),
                )
            }
            setOnClickPendingIntent(R.id.widget_action, action)
            setViewVisibility(R.id.controls, if (isTrackVisible) View.VISIBLE else View.GONE)

            setImageViewResource(
                R.id.play_pause, if (controls.showPause) R.drawable.ic_pause else R.drawable.ic_play,
            )
            setContentDescription(
                R.id.play_pause, context.getString(if (controls.showPause) R.string.pause else R.string.play),
            )
            setContentDescription(R.id.previous, context.getString(R.string.previous))
            setContentDescription(R.id.next, context.getString(R.string.next))
            bindButton(R.id.previous, MediaButton.PREVIOUS, controls)
            bindButton(R.id.play_pause, MediaButton.TOGGLE, controls)
            bindButton(R.id.next, MediaButton.NEXT, controls)
        }
    }

    private fun RemoteViews.bindButton(id: Int, button: MediaButton, controls: PlaybackControls) {
        val enabled = controls.commandFor(button) != null
        val pending = if (enabled) PendingIntent.getBroadcast(
            context, 0, Intent(context, SpotifyWidget::class.java).setAction(button.action),
            PendingIntent.FLAG_IMMUTABLE,
        ) else null
        setOnClickPendingIntent(id, pending)
        setBoolean(id, "setEnabled", enabled)
        setFloat(id, "setAlpha", if (enabled) 1f else .38f)
    }

    private fun settingsAction(): PendingIntent {
        val settings = MediaAccess.settingsIntents(context).firstNotNullOfOrNull { intent ->
            intent.resolveActivity(context.packageManager)?.let(intent::setComponent)
        }
        return activityAction(settings ?: Intent(context, MainActivity::class.java))
    }

    private fun spotifyAction(): PendingIntent? =
        context.packageManager.getLaunchIntentForPackage(SpotifySessions.SPOTIFY_PACKAGE)
            ?.let(::activityAction)

    private fun activityAction(intent: Intent) = PendingIntent.getActivity(
        context, 0, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun Bundle.positive(key: String) = getInt(key).takeIf { it > 0 }?.toFloat()

    @Suppress("DEPRECATION")
    private fun hostSizes(options: Bundle): List<SizeF> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
                .orEmpty()
        } else {
            options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty()
        }
}
