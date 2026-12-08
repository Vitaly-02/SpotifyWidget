package dev.spotifywidget

import android.media.session.PlaybackState

internal enum class MediaButton(val action: String) {
    PREVIOUS("dev.spotifywidget.action.PREVIOUS"),
    TOGGLE("dev.spotifywidget.action.TOGGLE"),
    NEXT("dev.spotifywidget.action.NEXT"),
}

internal enum class TransportCommand { PREVIOUS, PLAY, PAUSE, NEXT }

internal data class PlaybackControls(
    val showPause: Boolean,
    val actions: Long,
    val favorite: FavoriteOperation? = null,
) {
    fun commandFor(button: MediaButton): TransportCommand? = when (button) {
        MediaButton.PREVIOUS ->
            TransportCommand.PREVIOUS.takeIf { has(PlaybackState.ACTION_SKIP_TO_PREVIOUS) }
        MediaButton.NEXT ->
            TransportCommand.NEXT.takeIf { has(PlaybackState.ACTION_SKIP_TO_NEXT) }
        MediaButton.TOGGLE -> if (showPause) {
            TransportCommand.PAUSE.takeIf {
                has(PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
            }
        } else {
            TransportCommand.PLAY.takeIf {
                has(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE)
            }
        }
    }

    private fun has(mask: Long) = (actions and mask) != 0L

    companion object {
        val NONE = PlaybackControls(false, 0)

        fun from(state: PlaybackState?) =
            from(state?.state, state?.actions ?: 0).copy(favorite = FavoriteOperation.find(state)?.first)

        fun from(state: Int?, actions: Long): PlaybackControls {
            val showPause = when (state) {
                PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING,
                PlaybackState.STATE_CONNECTING, PlaybackState.STATE_FAST_FORWARDING,
                PlaybackState.STATE_REWINDING, PlaybackState.STATE_SKIPPING_TO_NEXT,
                PlaybackState.STATE_SKIPPING_TO_PREVIOUS, PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM,
                -> true
                else -> false
            }
            return PlaybackControls(showPause, actions)
        }
    }
}
