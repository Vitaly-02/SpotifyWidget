package dev.spotifywidget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

class SpotifyWidget : AppWidgetProvider() {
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
        val button = MediaButton.entries.firstOrNull { it.action == intent.action }
        if (button != null) {
            SpotifySessions.get(context).dispatch(button)
        } else {
            super.onReceive(context, intent)
        }
    }
}
