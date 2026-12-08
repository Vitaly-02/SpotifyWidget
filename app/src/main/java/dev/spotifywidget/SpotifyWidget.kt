package dev.spotifywidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

open class SpotifyWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        SpotifySessions.get(context).refresh(forceRender = true)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: Bundle,
    ) {
        SpotifySessions.get(context).refresh(forceRender = true)
    }

    override fun onDisabled(context: Context) {
        SpotifySessions.get(context).refresh()
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_LOCALE_CHANGED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            // A widget can still hold old text even when the playback state has not changed.
            SpotifySessions.get(context).refresh(forceRender = true)
            return
        }
        val favorite = FavoriteOperation.entries.firstOrNull { it.intentAction == intent.action }
        if (favorite != null) {
            intent.data?.let { SpotifySessions.get(context).dispatchFavorite(favorite, it) }
            return
        }
        val button = MediaButton.entries.firstOrNull { it.action == intent.action }
        if (button != null) {
            SpotifySessions.get(context).dispatch(button)
        } else {
            super.onReceive(context, intent)
        }
    }
}
