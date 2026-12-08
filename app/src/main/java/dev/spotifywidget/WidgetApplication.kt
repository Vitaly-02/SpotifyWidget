package dev.spotifywidget

import android.app.Application

internal class WidgetApplication : Application() {
    val sessions by lazy(LazyThreadSafetyMode.NONE) { SpotifySessions(this) }
}
