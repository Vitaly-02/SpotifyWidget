package dev.spotifywidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.SizeF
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
    private val lockScreenProvider = ComponentName(context, SpotifyLockScreenWidget::class.java)

    fun widgetIds(): IntArray =
        manager.getAppWidgetIds(provider) + manager.getAppWidgetIds(lockScreenProvider)

    fun render(ids: IntArray, state: WidgetState) {
        if (state != WidgetState.NoSession) {
            val action = if (state == WidgetState.AccessRequired) settingsAction() else null
            manager.updateAppWidget(ids, createViews(state, action))
            return
        }

        val dedicatedLockIds = manager.getAppWidgetIds(lockScreenProvider).toSet()
        val (hidden, visible) = ids.partition { id ->
            id in dedicatedLockIds || manager.getAppWidgetOptions(id)
                .getInt(AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY) and
                AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD != 0
        }
        if (hidden.isNotEmpty()) {
            manager.updateAppWidget(
                hidden.toIntArray(),
                RemoteViews(context.packageName, R.layout.widget_hidden),
            )
        }
        if (visible.isNotEmpty()) {
            manager.updateAppWidget(visible.toIntArray(), createViews(state, spotifyAction()))
        }
    }

    private fun createViews(state: WidgetState, action: PendingIntent?): RemoteViews {
        val session = state as? WidgetState.Session
        if (session == null) return panel(state, action, null, scroll = false)
        val track = session.track
        val title = track?.title ?: context.getString(
            if (track == null) R.string.spotify else R.string.unknown_title,
        )
        val artist = if (track == null) context.getString(R.string.waiting_for_track) else track.artist
        val caption = WidgetCaption.measure(context, listOfNotNull(title, artist).joinToString(" · "))
        val still = panel(state, action, caption, scroll = false)
        // Short captions fit even on older, narrower instances. For longer ones the
        // host chooses between still and scrolling text using the actual widget width.
        if (caption.requiredWidthDp <= 164f) return still
        return RemoteViews(
            mapOf(
                SizeF(1f, 1f) to panel(state, action, caption, scroll = true),
                SizeF(caption.requiredWidthDp, 1f) to still,
            ),
        )
    }

    private fun panel(
        state: WidgetState,
        action: PendingIntent?,
        caption: WidgetCaption?,
        scroll: Boolean,
    ): RemoteViews {
        val session = state as? WidgetState.Session
        val track = session?.track
        val controls = session?.controls ?: PlaybackControls.NONE
        val accent = SystemPalette.accentResource(context)

        return RemoteViews(context.packageName, R.layout.widget_now_playing).apply {
            // Resolve the chosen color in the widget host when it applies these views.
            setColor(R.id.widget_action, "setTextColor", accent)
            setColorStateList(R.id.play_pause, "setBackgroundTintList", accent)
            if (session?.artwork != null) setImageViewBitmap(R.id.art, session.artwork)
            else setImageViewResource(R.id.art, R.drawable.art_placeholder)

            val isTrackVisible = session != null
            setTextViewText(R.id.track_caption, caption?.text.orEmpty())
            setViewVisibility(R.id.track_caption, if (isTrackVisible && !scroll) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.marquee_container, if (scroll) View.VISIBLE else View.GONE)
            removeAllViews(R.id.marquee_container)
            if (scroll && caption != null) {
                addView(R.id.marquee_container, caption.marquee(context))
                setContentDescription(R.id.marquee_container, caption.text)
            }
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
            bindFavorite(track, controls.favorite, accent)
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

    private fun RemoteViews.bindFavorite(track: TrackText?, operation: FavoriteOperation?, accent: Int) {
        val target = track?.favoriteTarget()
        val pending = if (operation != null && target != null) PendingIntent.getBroadcast(
            context, 0,
            Intent(context, SpotifyWidget::class.java).setAction(operation.intentAction).setData(target),
            PendingIntent.FLAG_IMMUTABLE,
        ) else null
        setOnClickPendingIntent(R.id.favorite, pending)
        setViewVisibility(R.id.favorite, if (pending == null) View.GONE else View.VISIBLE)
        val saved = operation == FavoriteOperation.REMOVE
        setImageViewResource(R.id.favorite, if (saved) R.drawable.ic_favorite_saved else R.drawable.ic_favorite_add)
        setColorStateList(R.id.favorite, "setImageTintList", if (saved) accent else R.color.text)
        setContentDescription(
            R.id.favorite,
            context.getString(if (saved) R.string.favorite_remove else R.string.favorite_add),
        )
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
