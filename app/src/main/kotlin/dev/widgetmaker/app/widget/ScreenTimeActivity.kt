package dev.widgetmaker.app.widget

import android.app.Activity
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import dev.widgetmaker.app.providers.AppUsage
import dev.widgetmaker.app.providers.PhoneExtras

/**
 * What a tap on a screen time widget opens: the phone's own screen time page, or the usage access
 * setting while that is off. It shows nothing itself. It stays under the setting so the widgets
 * fill in as soon as access is switched on.
 */
class ScreenTimeActivity : Activity() {
    private var waiting = false
    private val granted = AppOpsManager.OnOpChangedListener { _, _ -> if (PhoneExtras(this).hasUsageAccess()) redraw() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        waiting = savedInstanceState != null
        getSystemService(AppOpsManager::class.java).startWatchingMode(AppOpsManager.OPSTR_GET_USAGE_STATS, packageName, granted)
        if (waiting) return
        if (PhoneExtras(this).hasUsageAccess()) {
            WidgetUpdater.refreshAll(applicationContext)
            startActivity(phonePage() ?: Intent(Settings.ACTION_SETTINGS))
            finish()
        } else {
            Toast.makeText(this, "Turn on usage access for Widget Studio to count screen time", Toast.LENGTH_LONG).show()
            runCatching { startActivity(PhoneExtras(this).usageAccessIntent()) }.onFailure { finish() }
        }
    }

    override fun onResume() {
        super.onResume()
        // The first resume is on the way to the setting; the second is coming back from it.
        if (waiting) finish()
        waiting = true
    }

    override fun onDestroy() {
        getSystemService(AppOpsManager::class.java).stopWatchingMode(granted)
        super.onDestroy()
    }

    private fun redraw() {
        AppUsage.get(this).forget()
        WidgetUpdater.refreshAll(applicationContext, force = true)
    }

    /** Digital Wellbeing on most phones, or Samsung's version of it. Null when the phone has neither. */
    private fun phonePage(): Intent? = PAGES.map { (app, screen) -> Intent().setClassName(app, screen) }
        .firstOrNull { i -> packageManager.resolveActivity(i, 0)?.activityInfo?.let { it.exported && it.permission == null } == true }

    companion object {
        private val PAGES = listOf(
            "com.google.android.apps.wellbeing" to "com.google.android.apps.wellbeing.settings.TopLevelSettingsActivity",
            "com.samsung.android.forest" to "com.samsung.android.forest.launcher.LauncherActivity",
        )

        fun intent(context: Context): Intent = Intent(context, ScreenTimeActivity::class.java)
    }
}
