package dev.spotifywidget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoriteOperationTest {
    @Test
    fun recognizesPublishedCollectionActionsWithOpaqueIds() {
        assertEquals(FavoriteOperation.ADD, FavoriteOperation.identify("opaque", "Add to collection"))
        assertEquals(FavoriteOperation.REMOVE, FavoriteOperation.identify("opaque", "Remove from collection"))
        assertEquals(FavoriteOperation.REMOVE, FavoriteOperation.identify("opaque", " Убрать из коллекции "))
    }

    @Test
    fun recognizesExplicitActionIdentifiersEvenWithAnotherLocale() {
        assertEquals(
            FavoriteOperation.ADD,
            FavoriteOperation.identify("com.spotify.example.ADD_TO_COLLECTION", "Zur Sammlung hinzufügen"),
        )
        assertEquals(
            FavoriteOperation.REMOVE,
            FavoriteOperation.identify("com.spotify.example.removeFromCollection", "Aus der Sammlung entfernen"),
        )
    }

    @Test
    fun skipsUnrelatedAmbiguousAndConflictingActions() {
        assertNull(FavoriteOperation.identify("add_to_playlist", "Add to playlist"))
        assertNull(FavoriteOperation.identify("toggle_like", "Like"))
        assertNull(FavoriteOperation.identify("start_radio", "Start radio"))
        assertNull(FavoriteOperation.identify("remove_from_collection", "Add to collection"))
    }
}
