package dev.spotifywidget

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Android 15+ already enforces edge-to-edge for this target SDK.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            @Suppress("DEPRECATION")
            window.setDecorFitsSystemWindows(false)
        }
        setContentView(R.layout.activity_main)
        findViewById<View>(R.id.setup_page).setOnApplyWindowInsetsListener { view, windowInsets ->
            val safe = windowInsets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
            )
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            WindowInsets.CONSUMED
        }
        findViewById<Button>(R.id.access_button).setOnClickListener {
            for (intent in MediaAccess.settingsIntents(this)) {
                try {
                    startActivity(intent)
                    return@setOnClickListener
                } catch (_: ActivityNotFoundException) {
                    // Some OEMs only expose the general notification-access list.
                } catch (_: SecurityException) {
                    // The OEM settings page may not be launchable by another app.
                }
            }
            Toast.makeText(this, R.string.settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onResume() {
        super.onResume()
        val hasAccess = MediaAccess.isGranted(this)
        findViewById<TextView>(R.id.access_status).setText(
            if (hasAccess) R.string.access_granted else R.string.access_not_granted,
        )
        findViewById<Button>(R.id.access_button).apply {
            setText(if (hasAccess) R.string.manage_access else R.string.grant_access)
            backgroundTintList = getColorStateList(SystemPalette.accentResource(context))
        }
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        val lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (night) 0 else lightBars, lightBars)
        SpotifySessions.get(this).refresh()
    }
}
