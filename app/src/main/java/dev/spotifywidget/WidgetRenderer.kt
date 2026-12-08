package dev.spotifywidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
        manager.updateAppWidget(ids, createViews(state, action))
    }

    private fun createViews(state: WidgetState, action: PendingIntent?): RemoteViews {
        val session = state as? WidgetState.Session
        val track = session?.track
        val controls = session?.controls ?: PlaybackControls.NONE

        return RemoteViews(context.packageName, R.layout.widget_now_playing).apply {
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
}
