package com.widgets.widgetsapp.widgets.shortcut

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import timber.log.Timber

/** A launcher app the user can pick. */
data class LauncherApp(val label: String, val app: AppShortcutOptions)

/** An installed app ready to draw and open. */
class ResolvedApp(val label: String, val icon: Drawable, val launch: Intent)

/**
 * Platform adapter for the package manager (01 §3). Sees only launcher apps, through the
 * launcher-intent `<queries>` entry (no `QUERY_ALL_PACKAGES`).
 */
interface InstalledApps {
    /** Launcher apps by label, this app left out. */
    fun launcherApps(context: Context): List<LauncherApp>

    /** The app, or null when it is not installed (or no longer has a launcher activity). */
    fun resolve(context: Context, app: AppShortcutOptions): ResolvedApp?

    /** The icon for a picker row, or null when the app is gone. */
    fun icon(context: Context, app: AppShortcutOptions): Drawable?
}

/** [InstalledApps] on the real package manager. */
object SystemInstalledApps : InstalledApps {
    override fun launcherApps(context: Context): List<LauncherApp> {
        val pm = context.packageManager
        val apps = pm.queryIntentActivities(launcherIntent(), PackageManager.MATCH_ALL)
            .filter { it.activityInfo.packageName != context.packageName }
            .map {
                LauncherApp(
                    it.loadLabel(pm).toString(),
                    AppShortcutOptions(it.activityInfo.packageName, it.activityInfo.name)
                )
            }
            .distinctBy { it.app }
            .sortedBy { it.label.lowercase() }
        Timber.d("launcher apps: %d", apps.size)
        return apps
    }

    override fun resolve(context: Context, app: AppShortcutOptions): ResolvedApp? {
        val pm = context.packageManager
        val info = find(pm, app)
        if (info == null) {
            Timber.i("app shortcut: app missing")
            return null
        }
        val component = ComponentName(info.activityInfo.packageName, info.activityInfo.name)
        val launch = launcherIntent()
            .setComponent(component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return ResolvedApp(info.loadLabel(pm).toString(), info.loadIcon(pm), launch)
    }

    override fun icon(context: Context, app: AppShortcutOptions): Drawable? =
        find(context.packageManager, app)?.loadIcon(context.packageManager)

    /** The chosen activity, or the package's launcher activity when it was renamed. */
    private fun find(pm: PackageManager, app: AppShortcutOptions): ResolveInfo? {
        val exact = launcherIntent().setComponent(ComponentName(app.packageName, app.activityName))
        return pm.resolveActivity(exact, 0)
            ?: pm.queryIntentActivities(launcherIntent().setPackage(app.packageName), 0)
                .firstOrNull()
    }

    private fun launcherIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
}
