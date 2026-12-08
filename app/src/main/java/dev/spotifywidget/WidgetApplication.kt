package dev.spotifywidget

import android.app.Application
import android.content.res.Configuration

internal class WidgetApplication : Application() {
    private val lazySessions = lazy(LazyThreadSafetyMode.NONE) { SpotifySessions(this) }
    val sessions by lazySessions

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The system can switch palettes without a playback or metadata change.
        if (lazySessions.isInitialized()) sessions.refresh(forceRender = true)
    }
}
