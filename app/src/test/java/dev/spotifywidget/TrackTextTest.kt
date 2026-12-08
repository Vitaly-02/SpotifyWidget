package dev.spotifywidget

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackTextTest {
    private val current = TrackText("track1", "Song", "Artist")

    @Test
    fun sameTrackRetainsFieldsMissingAfterPause() {
        assertEquals(current, TrackText("track1", null, null).withMissingFieldsFrom(current))
        assertEquals(current, TrackText(null, "Song", null).withMissingFieldsFrom(current))
    }

    @Test
    fun newTrackDoesNotInheritTheOldTracksFields() {
        val newItem = TrackText("track2", "Song", null)
        assertEquals(newItem, newItem.withMissingFieldsFrom(current))
    }
}
