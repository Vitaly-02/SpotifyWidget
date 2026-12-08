package dev.spotifywidget

internal data class TrackText(val id: String?, val title: String?, val artist: String?) {
    fun withMissingFieldsFrom(previous: TrackText?): TrackText {
        previous ?: return this
        val sameId = id != null && id == previous.id
        val sameTitle = title != null && title == previous.title &&
            (artist == null || artist == previous.artist)
        if (!sameId && !(id == null && sameTitle)) return this
        return TrackText(id ?: previous.id, title ?: previous.title, artist ?: previous.artist)
    }
}
