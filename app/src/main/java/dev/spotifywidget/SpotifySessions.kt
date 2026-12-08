package dev.spotifywidget

import android.app.Application
import android.content.Context
import android.database.ContentObserver
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import java.util.concurrent.Executors
import java.util.concurrent.Future

/** One main-thread subscription serves every widget, regardless of which host owns it. */
internal class SpotifySessions(private val context: Application) {
    private val sessionManager = context.getSystemService(MediaSessionManager::class.java)
    private val renderer = WidgetRenderer(context)
    private val component = MediaAccess.component(context)
    private val main = Handler(Looper.getMainLooper())
    private val artWorker = Executors.newSingleThreadExecutor()

    private var sessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private var controller: MediaController? = null
    private var callback: MediaController.Callback? = null
    private var track: TrackText? = null
    private var artwork: Bitmap? = null
    private var controls = PlaybackControls.NONE
    private var artWork: Future<*>? = null
    private var artRevision = 0L
    private var lastRendered: WidgetState? = null
    private var observingAccess = false
    private val accessObserver = object : ContentObserver(main) {
        override fun onChange(selfChange: Boolean) = refresh()
    }

    fun listenerConnected() {
        // Reinstall the listener and read a fresh snapshot after each system bind.
        removeSessionsListener()
        refresh(forceRender = true, readMetadata = true)
    }

    fun refresh(
        forceRender: Boolean = false,
        readMetadata: Boolean = false,
        exclude: MediaSession.Token? = null,
    ) {
        val ids = renderer.widgetIds()
        if (!canTrack(ids, forceRender)) return

        try {
            ensureSessionsListener()
            val spotify = sessionManager.getActiveSessions(component).firstOrNull {
                it.packageName == SPOTIFY_PACKAGE && it.sessionToken != exclude
            }
            select(spotify, readMetadata)
            publish(ids, currentState(), forceRender)
        } catch (_: SecurityException) {
            // Permission may have changed between the check and the Binder call.
            stopTracking()
            val state = if (MediaAccess.isGranted(context)) WidgetState.NoSession
            else WidgetState.AccessRequired
            publish(ids, state, forceRender)
        }
    }

    fun dispatch(button: MediaButton) {
        // Revalidate the live controller and action even if the host cached old RemoteViews.
        refresh()
        val selected = controller ?: return
        val command = PlaybackControls.from(selected.playbackState).commandFor(button) ?: return
        if (!MediaAccess.isGranted(context)) {
            refresh()
            return
        }
        val transport = selected.transportControls
        try {
            when (command) {
                TransportCommand.PREVIOUS -> transport.skipToPrevious()
                TransportCommand.PLAY -> transport.play()
                TransportCommand.PAUSE -> transport.pause()
                TransportCommand.NEXT -> transport.skipToNext()
            }
        } catch (_: SecurityException) {
            refresh()
        }
    }

    fun dispatchFavorite(operation: FavoriteOperation, target: Uri) {
        refresh()
        val selected = controller ?: return
        val liveTrack = selected.metadata?.toTrackText()?.withMissingFieldsFrom(track) ?: track
        if (liveTrack?.favoriteTarget() != target) return
        val (available, action) = FavoriteOperation.find(selected.playbackState) ?: return
        if (available != operation || !MediaAccess.isGranted(context)) return
        try {
            // Forward Spotify's actual action and arguments. Only a later state update
            // from Spotify changes which icon is displayed.
            selected.transportControls.sendCustomAction(action, action.extras)
        } catch (_: SecurityException) {
            refresh()
        }
    }

    private fun canTrack(ids: IntArray, forceRender: Boolean = false): Boolean {
        if (ids.isEmpty()) {
            if (observingAccess) {
                context.contentResolver.unregisterContentObserver(accessObserver)
                observingAccess = false
            }
            stopTracking()
            lastRendered = null
            return false
        }
        if (!observingAccess) {
            context.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(ENABLED_NOTIFICATION_LISTENERS), false, accessObserver,
            )
            observingAccess = true
        }
        if (!MediaAccess.isGranted(context)) {
            stopTracking()
            publish(ids, WidgetState.AccessRequired, forceRender)
            return false
        }
        return true
    }

    private fun ensureSessionsListener() {
        if (sessionsListener != null) return
        val listener = object : MediaSessionManager.OnActiveSessionsChangedListener {
            override fun onActiveSessionsChanged(controllers: MutableList<MediaController>?) {
                if (sessionsListener === this) refresh()
            }
        }
        sessionManager.addOnActiveSessionsChangedListener(listener, component, main)
        sessionsListener = listener
    }

    private fun select(selected: MediaController?, readMetadata: Boolean) {
        val changed = selected?.sessionToken != controller?.sessionToken
        if (changed) clearTrack()
        if (changed && selected != null) {
            controller = selected
            val sessionCallback = object : MediaController.Callback() {
                override fun onMetadataChanged(metadata: MediaMetadata?) {
                    if (callback !== this) return
                    val ids = renderer.widgetIds()
                    if (!canTrack(ids)) return
                    acceptMetadata(metadata)
                    publish(ids, currentState())
                }

                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    if (callback !== this) return
                    val ids = renderer.widgetIds()
                    if (!canTrack(ids)) return
                    controls = PlaybackControls.from(state)
                    publish(ids, currentState())
                }

                override fun onSessionDestroyed() {
                    if (callback === this) refresh(exclude = selected.sessionToken)
                }
            }
            callback = sessionCallback
            selected.registerCallback(sessionCallback, main)
        }
        // Register before reading, so a change racing the initial read still has a callback.
        controller?.let {
            controls = PlaybackControls.from(it.playbackState)
            if (changed || readMetadata) acceptMetadata(it.metadata)
        }
    }

    private fun acceptMetadata(metadata: MediaMetadata?) {
        if (metadata == null) return // Paused sessions can temporarily clear their metadata.
        val newTrack = metadata.toTrackText()?.withMissingFieldsFrom(track) ?: return
        if (newTrack != track) {
            artwork = null
            cancelArt()
            track = newTrack
        }
        val source = Artwork.from(metadata) ?: return
        cancelArt()
        val revision = artRevision
        artWork = artWorker.submit {
            val decoded = source.load(context)
            main.post {
                if (revision != artRevision) return@post
                artWork = null
                val ids = renderer.widgetIds()
                if (canTrack(ids) && decoded != null) {
                    artwork = decoded
                    publish(ids, currentState())
                }
            }
        }
    }

    private fun MediaMetadata.toTrackText(): TrackText? {
        val id = text(MediaMetadata.METADATA_KEY_MEDIA_ID)
        val title = text(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        val artist = text(
            MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,
            MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_AUTHOR,
        )
        return if (id == null && title == null && artist == null) null else TrackText(id, title, artist)
    }

    private fun MediaMetadata.text(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { getText(it)?.toString()?.trim()?.take(2048)?.ifBlank { null } }

    private fun currentState(): WidgetState = if (controller == null) WidgetState.NoSession
    else WidgetState.Session(track, artwork, controls)

    private fun publish(ids: IntArray, state: WidgetState, force: Boolean = false) {
        if (force || state != lastRendered) {
            renderer.render(ids, state)
            lastRendered = state
        }
    }

    private fun removeSessionsListener() {
        sessionsListener?.let(sessionManager::removeOnActiveSessionsChangedListener)
        sessionsListener = null
    }

    private fun stopTracking() {
        removeSessionsListener()
        clearTrack()
    }

    private fun clearTrack() {
        callback?.let { controller?.unregisterCallback(it) }
        callback = null
        controller = null
        track = null
        artwork = null
        controls = PlaybackControls.NONE
        cancelArt()
    }

    private fun cancelArt() {
        ++artRevision
        artWork?.cancel(true)
        artWork = null
    }

    companion object {
        const val SPOTIFY_PACKAGE = "com.spotify.music"
        private const val ENABLED_NOTIFICATION_LISTENERS = "enabled_notification_listeners"

        fun get(context: Context): SpotifySessions =
            (context.applicationContext as WidgetApplication).sessions
    }
}
