package com.widgets.widgetsapp.widgets.provider

import android.content.ComponentName
import android.content.pm.PackageManager
import android.graphics.Color
import androidx.room.Room
import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.db.WidgetStatus
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.core.fabric.color.ColorMath
import com.widgets.widgetsapp.core.fabric.color.ContrastRole
import com.widgets.widgetsapp.core.fabric.engine.AssetTileSource
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.lifecycle.WidgetLifecycle
import com.widgets.widgetsapp.widgets.render.WidgetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * T1 regression matrix (#146): every provider in [WidgetProviders.ALL] and every definition it
 * hosts gets the same checks, so a new provider is covered the moment it joins the table.
 * Provider XML against the size class; bakes at the XML's minimum, the target cells and a large
 * resize, with the guarded ink checked on the baked pixels; a row that survives process death;
 * removal and restore. The face images themselves are locked by `WidgetGoldenTest`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetMatrixTest {
    private val app = RuntimeEnvironment.getApplication()
    private val engine = FabricEngine(AssetTileSource(app.assets))
    private val renderer = FabricRenderer(engine, CACHE_BYTES, Dispatchers.Unconfined)

    private data class Info(
        val minWidthDp: Int,
        val minHeightDp: Int,
        val targetCells: Pair<Int, Int>,
        val resizeMode: Int,
        val updatePeriodMillis: Int,
        val configure: String?,
        val description: Int,
        val categories: Int
    )

    private fun cells(sizeClass: String): Pair<Int, Int> =
        sizeClass.split("x").map(String::toInt).let { (w, h) -> w to h }

    private fun info(provider: ProviderSpec): Info {
        val component = ComponentName(app, provider.receiver)
        val meta = app.packageManager
            .getReceiverInfo(component, PackageManager.GET_META_DATA)
            .metaData
        val xmlId = meta.getInt(PROVIDER_META)
        assertTrue("${provider.key}: no provider XML", xmlId != 0)
        val parser = app.resources.getXml(xmlId)
        while (parser.next() != org.xmlpull.v1.XmlPullParser.START_TAG) Unit
        fun dp(name: String) = DP.find(parser.getAttributeValue(ANDROID, name).orEmpty())
            ?.groupValues?.get(1)?.toFloat()?.toInt() ?: -1
        fun int(name: String) = parser.getAttributeIntValue(ANDROID, name, -1)
        return Info(
            minWidthDp = dp("minWidth"),
            minHeightDp = dp("minHeight"),
            targetCells = int("targetCellWidth") to int("targetCellHeight"),
            resizeMode = int("resizeMode"),
            updatePeriodMillis = int("updatePeriodMillis"),
            configure = parser.getAttributeValue(ANDROID, "configure"),
            description = parser.getAttributeResourceValue(ANDROID, "description", 0),
            categories = int("widgetCategory")
        ).also { parser.close() }
    }

    @Test
    fun providerXmlMatchesTheSizeClass() {
        val failures = WidgetProviders.ALL.flatMap { p ->
            val i = info(p)
            val (w, h) = cells(p.sizeClass)
            listOfNotNull(
                "target cells ${i.targetCells}".takeIf { i.targetCells != (w to h) },
                // Android's sizing rule: n cells need 70n - 30 dp.
                "min ${i.minWidthDp}x${i.minHeightDp} dp"
                    .takeIf { i.minWidthDp != cellsToDp(w) || i.minHeightDp != cellsToDp(h) },
                "resize mode ${i.resizeMode}".takeIf { i.resizeMode != RESIZE_BOTH },
                "updatePeriodMillis ${i.updatePeriodMillis}".takeIf { i.updatePeriodMillis != 0 },
                "configure ${i.configure}".takeIf { i.configure != CONFIGURE },
                "no description".takeIf { i.description == 0 },
                "category ${i.categories}".takeIf { i.categories != HOME_SCREEN }
            ).map { "${p.key}: $it" }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun everyResizeKeepsShapeSizeAndContrast() = runBlocking {
        val failures = WidgetProviders.ALL.flatMap { p ->
            val i = info(p)
            val (w, h) = cells(p.sizeClass)
            val sizes = listOf(
                "min" to (i.minWidthDp.toFloat() to i.minHeightDp.toFloat()),
                "target" to (w * CELL_DP to h * CELL_DP),
                "large" to LARGE
            )
            sizes.flatMap { (label, size) ->
                LOOKS.flatMap { choice -> check(p, label, size, choice) }
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private suspend fun check(
        p: ProviderSpec,
        label: String,
        size: Pair<Float, Float>,
        choice: FabricChoice
    ): List<String> {
        val state = WidgetState(1, claimed = true, choice, "matrix", p.defaultDefinition)
        val spec = state.spec(size.first, size.second, DENSITY, night = false, p.shape)
        val baked = renderer.bake(spec)
        val name = "${p.key} $label ${choice.preset} ${choice.appearance}"
        val out = mutableListOf<String>()
        if (baked.bitmap.width != spec.widthPx || baked.bitmap.height != spec.heightPx) {
            out += "$name: ${baked.bitmap.width}x${baked.bitmap.height}, not the spec size"
        }
        if (Color.alpha(baked.bitmap.getPixel(0, 0)) != 0) out += "$name: corner not clipped"
        val behind = engine.textBackground(baked.bitmap, spec)
        listOf(
            ContrastRole.PRIMARY_TEXT to baked.colors.ink,
            ContrastRole.SECONDARY_TEXT to baked.colors.secondaryInk,
            ContrastRole.ACCENT_GRAPHIC to baked.colors.accent
        ).forEach { (role, color) ->
            val ratio = ColorMath.contrast(color, behind)
            if (ratio < role.minimum) out += "$name $role: %.2f".format(ratio)
        }
        renderer.evict("matrix")
        return out
    }

    @Test
    fun storedWidgetsSurviveProcessDeath() = runBlocking {
        val name = "matrix-${System.nanoTime()}.db"
        val choice = FabricChoice(preset = "indigo", appearance = "DARK", shade = 2)
        val placed = definitions().mapIndexed { n, (p, id) ->
            val appWidgetId = FIRST_ID + n
            withRepo(name) {
                it.createFromChoice(appWidgetId, p.key, p.sizeClass, id, choice.encode(), "{}")
            }
            Triple(appWidgetId, p, id)
        }
        // A new database object reads the file again, as a new process would.
        val failures = withRepo(name) { repo ->
            placed.mapNotNull { (appWidgetId, p, id) ->
                val state = WidgetState.of(
                    appWidgetId,
                    repo.instance(appWidgetId),
                    p.defaultDefinition
                )
                "$id: $state".takeUnless {
                    state.claimed && state.definitionId == id && state.choice == choice
                }
            }
        }
        app.deleteDatabase(name)
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun removalAndRestoreWorkForEveryDefinition() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app, FabricDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = WidgetRepository(db, db.widgetDao(), db.pendingDao()) { 1_000L }
        val lifecycle = WidgetLifecycle(repo, renderer, listOf(app.filesDir))
        val defs = definitions()
        defs.forEachIndexed { n, (p, id) ->
            repo.createFromChoice(FIRST_ID + n, p.key, p.sizeClass, id, "{}", "{}")
        }
        val old = IntArray(defs.size) { FIRST_ID + it }
        val new = IntArray(defs.size) { RESTORED_ID + it }
        lifecycle.restored(old, new, liveIds = new.toSet())
        defs.forEachIndexed { n, (_, id) ->
            assertNull(repo.instance(old[n]))
            val row = repo.instance(new[n])
            assertEquals(id, row?.instance?.definitionId)
            assertEquals(WidgetStatus.ACTIVE, row?.instance?.status)
        }
        lifecycle.deleted(new)
        new.forEach { assertNull(repo.instance(it)) }
        db.close()
    }

    @Test
    fun theMatrixCoversEveryProviderAndDefinition() {
        assertEquals(7, WidgetProviders.ALL.size)
        assertEquals(10, definitions().size)
    }

    private fun definitions(): List<Pair<ProviderSpec, String>> =
        WidgetProviders.ALL.flatMap { p -> p.definitionIds.map { p to it } }

    private suspend fun <T> withRepo(name: String, block: suspend (WidgetRepository) -> T): T {
        val db = Room.databaseBuilder(app, FabricDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()
        return try {
            block(WidgetRepository(db, db.widgetDao(), db.pendingDao()) { 1_000L })
        } finally {
            db.close()
        }
    }

    private companion object {
        const val ANDROID = "http://schemas.android.com/apk/res/android"
        const val PROVIDER_META = "android.appwidget.provider"
        const val CONFIGURE = "com.widgets.widgetsapp.pin.ConfigureActivity"
        const val RESIZE_BOTH = 3 // horizontal | vertical
        const val HOME_SCREEN = 1
        const val CACHE_BYTES = 16_000_000
        const val DENSITY = 2f
        const val CELL_DP = 80f
        const val FIRST_ID = 100
        const val RESTORED_ID = 200
        val LARGE = 340f to 420f // about 4x5 cells on the realme, the profiled large size
        val DP = Regex("""^([0-9.]+)(dp|dip)$""")
        val LOOKS = listOf("ivory", "indigo").flatMap { preset ->
            listOf("LIGHT", "DARK").map { FabricChoice(preset = preset, appearance = it) }
        }

        fun cellsToDp(cells: Int) = 70 * cells - 30
    }
}
