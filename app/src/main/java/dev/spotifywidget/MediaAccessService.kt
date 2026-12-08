package dev.spotifywidget

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService

internal class MediaAccessService : NotificationListenerService() {
    private var connected = false

    override fun onListenerConnected() {
        connected = true
        SpotifySessions.get(this).listenerConnected()
    }

    override fun onListenerDisconnected() {
        connected = false
        SpotifySessions.get(this).refresh()
    }

    override fun onDestroy() {
        if (connected) SpotifySessions.get(this).refresh()
        super.onDestroy()
    }
}

internal object MediaAccess {
    fun component(context: Context) = ComponentName(context, MediaAccessService::class.java)

    fun isGranted(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(component(context))

    fun settingsIntents(context: Context) = listOf(
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            component(context).flattenToString(),
        ),
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
    )
}
