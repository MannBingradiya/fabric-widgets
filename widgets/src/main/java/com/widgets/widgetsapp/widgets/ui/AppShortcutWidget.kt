package com.widgets.widgetsapp.widgets.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.clock.ClockFonts
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.render.PatchPixels
import com.widgets.widgetsapp.widgets.render.WidgetState
import com.widgets.widgetsapp.widgets.shortcut.AppShortcut
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutPainter
import com.widgets.widgetsapp.widgets.shortcut.ShortcutInk
import com.widgets.widgetsapp.widgets.shortcut.ShortcutTile
import com.widgets.widgetsapp.widgets.shortcut.SystemInstalledApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * `app_shortcut` (W3c): the baked cloth with the app's icon and name. A tap opens the app; with no
 * app chosen, or the app uninstalled, the tile is a placeholder and a tap opens the app picker.
 */
class AppShortcutWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val deps = WidgetEntryPoint.get(context)
        val row = deps.repository().instance(appWidgetId)
        val state = WidgetState.of(appWidgetId, row, AppShortcut.DEFINITION_ID)
        val chosen = AppShortcutOptions.fromConfig(row?.config?.configJson)
        val resolved = chosen?.let { SystemInstalledApps.resolve(context, it) }
        val tile = when {
            resolved != null -> ShortcutTile.Icon(resolved.label, resolved.icon)
            chosen != null ->
                ShortcutTile.Placeholder(context.getString(R.string.app_shortcut_missing), true)
            else -> ShortcutTile.Placeholder(context.getString(R.string.app_shortcut_choose), false)
        }
        val tap = resolved?.launch ?: pickAppIntent(context, appWidgetId)
        Timber.d(
            "shortcut provideGlance id=%d claimed=%b chosen=%b installed=%b",
            appWidgetId,
            state.claimed,
            chosen != null,
            resolved != null
        )
        provideContent {
            FabricCloth(
                state,
                deps.renderer(),
                prepare = { c, spec, colors -> shortcutFace(c, spec, colors, tile) },
                face = { face, _ -> PatchImage(face) },
                faceKey = tile,
                tap = tap
            )
        }
    }
}

/** Bakes the shortcut face off the main thread. */
internal suspend fun shortcutFace(
    context: Context,
    spec: FabricSpec,
    colors: ResolvedColors,
    tile: ShortcutTile
): PatchBitmap = withContext(Dispatchers.Default) {
    val patch = PatchPixels.of(spec)
    val bitmap = AppShortcutPainter.paint(
        patch,
        ClockFonts.sans(context),
        tile,
        ShortcutInk(colors.ink, colors.accent)
    )
    val description = when (tile) {
        is ShortcutTile.Icon -> context.getString(R.string.app_shortcut_open, tile.label)
        is ShortcutTile.Placeholder -> tile.label
    }
    Timber.d("shortcut face %dx%dpx icon=%b", patch.width, patch.height, tile is ShortcutTile.Icon)
    PatchBitmap(patch, bitmap, description)
}

/** Opens `ConfigureActivity` on the app picker for this widget. */
internal fun pickAppIntent(context: Context, appWidgetId: Int): Intent = Intent()
    .setComponent(ComponentName(context.packageName, ClockAnalog.CONFIGURE_ACTIVITY))
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    .putExtra(AppShortcut.EXTRA_PICK_APP, true)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
