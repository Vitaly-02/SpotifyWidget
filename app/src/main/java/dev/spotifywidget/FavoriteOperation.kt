package dev.spotifywidget

import android.media.session.PlaybackState
import android.net.Uri
import java.util.Locale

/** Interpret collection actions only on the already selected Spotify session. */
internal enum class FavoriteOperation(val intentAction: String) {
    ADD("dev.spotifywidget.action.ADD_FAVORITE"),
    REMOVE("dev.spotifywidget.action.REMOVE_FAVORITE");

    companion object {
        fun find(state: PlaybackState?): Pair<FavoriteOperation, PlaybackState.CustomAction>? =
            state?.customActions.orEmpty().mapNotNull { action ->
                identify(action.action, action.name)?.let { it to action }
            }.singleOrNull()

        fun identify(actionId: String, label: CharSequence): FavoriteOperation? {
            val id = actionId.substringAfterLast('.').lowercase(Locale.ROOT)
            val named = when (label.toString().replace('\u00a0', ' ').trim().lowercase(Locale.ROOT)) {
                "add to collection", "add to liked songs", "save to your library",
                "добавить в коллекцию", "добавить в любимые треки", "сохранить в медиатеку" -> ADD
                "remove from collection", "remove from liked songs", "remove from your library",
                "удалить из коллекции", "убрать из коллекции", "удалить из любимых треков",
                "убрать из любимых треков", "удалить из медиатеки", "убрать из медиатеки" -> REMOVE
                else -> null
            }
            val byId = when (id) {
                "add_to_collection", "addtocollection", "add_to_liked_songs" -> ADD
                "remove_from_collection", "removefromcollection", "remove_from_liked_songs" -> REMOVE
                else -> null
            }
            return if (named != null && byId != null && named != byId) null else named ?: byId
        }
    }
}

/** Keep an old PendingIntent from changing the collection status of a different track. */
internal fun TrackText.favoriteTarget(): Uri? {
    if (id == null && title == null) return null
    return Uri.Builder().scheme("spotifywidget").authority("favorite")
        .appendPath(id.orEmpty()).appendPath(title.orEmpty()).appendPath(artist.orEmpty()).build()
}
