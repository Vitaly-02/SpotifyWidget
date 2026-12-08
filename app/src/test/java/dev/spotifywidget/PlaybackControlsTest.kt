package dev.spotifywidget

import android.media.session.PlaybackState
import org.junit.Assert.*
import org.junit.Test

class PlaybackControlsTest {
    @Test
    fun pausedSessionCanPlayButCannotSkipUnlessAdvertised() {
        val controls = PlaybackControls.from(
            PlaybackState.STATE_PAUSED,
            PlaybackState.ACTION_PLAY or PlaybackState.ACTION_SKIP_TO_NEXT,
        )
        assertFalse(controls.showPause)
        assertEquals(TransportCommand.PLAY, controls.commandFor(MediaButton.TOGGLE))
        assertNull(controls.commandFor(MediaButton.PREVIOUS))
        assertEquals(TransportCommand.NEXT, controls.commandFor(MediaButton.NEXT))
    }

    @Test
    fun sessionWithToggleActionMapsToTheCorrectTransportCommand() {
        val actions = PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        val playing = PlaybackControls.from(PlaybackState.STATE_PLAYING, actions)
        assertTrue(playing.showPause)
        assertEquals(TransportCommand.PAUSE, playing.commandFor(MediaButton.TOGGLE))
        assertEquals(TransportCommand.PREVIOUS, playing.commandFor(MediaButton.PREVIOUS))
        val paused = PlaybackControls.from(PlaybackState.STATE_PAUSED, actions)
        assertEquals(TransportCommand.PLAY, paused.commandFor(MediaButton.TOGGLE))
    }

    @Test
    fun unavailableActionsAreDisabled() {
        val noActions = PlaybackControls.NONE
        for (button in MediaButton.entries) assertNull(noActions.commandFor(button))
        val buffering = PlaybackControls.from(PlaybackState.STATE_BUFFERING, PlaybackState.ACTION_PLAY)
        assertTrue(buffering.showPause)
        assertNull(buffering.commandFor(MediaButton.TOGGLE))
    }
}
