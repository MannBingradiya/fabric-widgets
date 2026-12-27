package com.widgets.widgetsapp.widgets.shortcut

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import androidx.room.Room
import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.clock.ClockFonts
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import com.widgets.widgetsapp.widgets.render.PatchPixels
import com.widgets.widgetsapp.widgets.ui.pickAppIntent
import com.widgets.widgetsapp.widgets.ui.shortcutFace
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppShortcutTest {
    private val app = RuntimeEnvironment.getApplication()
    private val notes = AppShortcutOptions("com.example.notes", "com.example.notes.Main")
    private val db = Room.inMemoryDatabaseBuilder(app, FabricDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private var now = 100_000L
    private val repo = WidgetRepository(db, db.widgetDao(), db.pendingDao()) { now }
    private val refreshed = mutableListOf<Int>()
    private val setup =
        AppShortcutSetup(repo, { _: Context, id: Int -> refreshed += id }, { _, id ->
            if (id < 10) WidgetProviders.APP_SHORTCUT else WidgetProviders.ANALOG
        }) { now }
    private val accent = Color.rgb(200, 30, 30)
    private val ink = ShortcutInk(Color.BLACK, accent)

    @After
    fun close() = db.close()

    private fun install(packageName: String, activity: String, label: String) {
        val component = ComponentName(packageName, activity)
        val pm = shadowOf(app.packageManager)
        pm.addActivityIfNotPresent(component)
        pm.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        )
        pm.getInternalMutablePackageInfo(packageName).applicationInfo?.let {
            it.nonLocalizedLabel = label
        }
        pm.getInternalMutablePackageInfo(packageName).activities?.forEach {
            it.nonLocalizedLabel = label
        }
    }

    @Test
    fun optionsValidateAndRoundTrip() {
        assertEquals(notes, AppShortcutOptions.from(notes.toJson()))
        assertEquals(notes, AppShortcutOptions.fromConfig(notes.configJson()))
        assertNull(AppShortcutOptions.from(null))
        assertNull(AppShortcutOptions.from(JsonObject(emptyMap())))
        assertNull(AppShortcutOptions.from(AppShortcutOptions("notes", "Main").toJson()))
        assertNull(AppShortcutOptions.from(AppShortcutOptions("com.example.notes", " ").toJson()))
        assertNull(
            AppShortcutOptions.from(JsonObject(mapOf("packageName" to JsonObject(emptyMap()))))
        )
        assertNull(AppShortcutOptions.fromConfig(null))
        assertNull(AppShortcutOptions.fromConfig("not json"))
        assertNull(AppShortcutOptions.fromConfig("""{"widgetId":"app_shortcut"}"""))
        assertEquals(
            notes,
            AppShortcutOptions.from(
                JsonObject(
                    mapOf(
                        "packageName" to JsonPrimitive(notes.packageName),
                        "activityName" to JsonPrimitive(notes.activityName),
                        "later" to JsonPrimitive(1)
                    )
                )
            )
        )
    }

    @Test
    fun installedAppsSeeLauncherAppsOnly() {
        install("com.example.zeta", "com.example.zeta.Main", "Zeta")
        install(notes.packageName, notes.activityName, "Notes")
        install(app.packageName, "com.widgets.widgetsapp.MainActivity", "Self")
        val apps = SystemInstalledApps.launcherApps(app)
        assertEquals(listOf("Notes", "Zeta"), apps.map { it.label })
        assertEquals(notes, apps.first().app)

        val resolved = checkNotNull(SystemInstalledApps.resolve(app, notes))
        assertEquals("Notes", resolved.label)
        assertEquals(
            ComponentName(notes.packageName, notes.activityName),
            resolved.launch.component
        )
        assertTrue(resolved.launch.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertNotNull(SystemInstalledApps.icon(app, notes))

        // A renamed launcher activity is found through its package.
        val renamed = notes.copy(activityName = "com.example.notes.Old")
        assertEquals(
            notes.activityName,
            SystemInstalledApps.resolve(app, renamed)?.launch?.component?.className
        )
        val gone = AppShortcutOptions("com.example.gone", "com.example.gone.Main")
        assertNull(SystemInstalledApps.resolve(app, gone))
        assertNull(SystemInstalledApps.icon(app, gone))
    }

    @Test
    fun painterDrawsIconOrPlaceholderAndLabel() {
        val patch = PatchPixels(0, 0, 200, 200, 0f)
        val side = AppShortcutPainter.iconSide(patch)
        assertEquals(112f, side) // min(140, 112)
        assertEquals(18f, AppShortcutPainter.labelSize(patch))
        val sans = ClockFonts.sans(app)

        val square = AppShortcutPainter.paint(
            patch,
            sans,
            ShortcutTile.Icon("Notes", ColorDrawable(Color.BLUE)),
            ink
        )
        assertEquals(Color.BLUE, square.getPixel(100, 60))

        val adaptive = AdaptiveIconDrawable(ColorDrawable(Color.GREEN), ColorDrawable(Color.GREEN))
        val clipped = AppShortcutPainter.paint(patch, sans, ShortcutTile.Icon("A", adaptive), ink)
        val top = ((200 - (side + 0.25f * patch.em + 22f)) / 2f).toInt()
        assertEquals(Color.GREEN, clipped.getPixel(100, top + 50))
        // The rounded corner leaves the square's corner empty.
        assertEquals(0, Color.alpha(clipped.getPixel(45, top + 1)))

        val placeholder = AppShortcutPainter.paint(
            patch,
            sans,
            ShortcutTile.Placeholder("Choose app", false),
            ink
        )
        assertTrue(countAccent(placeholder) > 0)
        val missing = AppShortcutPainter.paint(
            patch,
            sans,
            ShortcutTile.Placeholder("Gone", true),
            ink
        )
        assertEquals(0, countAccent(missing)) // dimmed glyph
        // The label is drawn in the ink below the icon.
        val labelInk = (0 until 200).sumOf { x ->
            (150 until 200).count { y -> square.getPixel(x, y) == Color.BLACK }
        }
        assertTrue(labelInk > 0)
    }

    @Test
    fun faceDescribesTheTileAndPickIntentOpensSetUp() = runBlocking {
        val spec = FabricChoice().toSpec(120, 120, 2f, "t", night = false)
        val colors = ColorResolver.resolve(spec.normalized().colors)
        val icon = shortcutFace(app, spec, colors, ShortcutTile.Icon("Notes", ColorDrawable(0)))
        assertEquals(app.getString(R.string.app_shortcut_open, "Notes"), icon.description)
        val empty = shortcutFace(app, spec, colors, ShortcutTile.Placeholder("Choose app", false))
        assertEquals("Choose app", empty.description)

        val intent = pickAppIntent(app, 7)
        assertEquals(7, intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1))
        assertTrue(intent.getBooleanExtra(AppShortcut.EXTRA_PICK_APP, false))
        assertTrue(intent.component!!.className.endsWith("ConfigureActivity"))
    }

    @Test
    fun setUpAsksForTheAppOnlyWhenNeeded() = runBlocking {
        assertFalse(setup.isAppShortcut(app, 20))
        assertFalse(setup.needsApp(app, 20, requested = true))
        assertFalse(setup.needsApp(app, 1, requested = true)) // no row yet
        assertFalse(setup.saveApp(app, 1, notes))

        repo.createFromChoice(1, AppShortcut.PROVIDER_KEY, "1x1", "app_shortcut", "{}", "{}")
        assertTrue(setup.needsApp(app, 1, requested = false)) // no app yet
        assertTrue(setup.saveApp(app, 1, notes))
        assertEquals(listOf(1), refreshed)
        assertEquals(
            notes,
            AppShortcutOptions.fromConfig(repo.instance(1)?.config?.configJson)
        )
        assertFalse(setup.needsApp(app, 1, requested = false)) // fresh pin with an app
        assertTrue(setup.needsApp(app, 1, requested = true))
        now += AppShortcutSetup.RECONFIGURE_AFTER_MS + 1
        assertTrue(setup.needsApp(app, 1, requested = false)) // launcher reconfigure
    }

    private fun countAccent(bitmap: android.graphics.Bitmap) = (0 until bitmap.width).sumOf { x ->
        (0 until bitmap.height).count { y ->
            val p = bitmap.getPixel(x, y)
            Color.alpha(p) == 255 && p and 0xFFFFFF == accent and 0xFFFFFF
        }
    }
}
