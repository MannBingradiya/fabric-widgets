package com.widgets.widgetsapp.widgets.lifecycle

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.room.Room
import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.db.WidgetStatus
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.pin.PinClaimer
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import com.widgets.widgetsapp.widgets.render.WidgetState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * T1 backup/restore (#168): after a new-phone restore the launcher gives our widgets new ids and
 * sends `onRestored(old, new)`. Each widget must come back claimed under its new id with its own
 * look, a widget the launcher did not bring back becomes orphaned, and a widget drawn before the
 * remap finishes shows the set-up note until the redraw.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RestoreFlowTest {
    private val app = RuntimeEnvironment.getApplication()
    private val db = Room.inMemoryDatabaseBuilder(app, FabricDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val repo = WidgetRepository(db, db.widgetDao(), db.pendingDao()) { 1_000L }
    private val manager = AppWidgetManager.getInstance(app)
    private val analog = ComponentName(app, WidgetProviders.ANALOG.receiver)

    private val ivory = """{"material":"LINEN","preset":"ivory"}"""
    private val indigo = """{"material":"DENIM","preset":"indigo"}"""

    @Before
    fun setUp() {
        WidgetEntryPoint.override = object : WidgetEntryPoint {
            override fun repository() = repo
            override fun renderer() = FabricRenderer(FabricEngine())
            override fun pinClaimer() =
                PinClaimer(repo, { _, _ -> }) { _, _ -> WidgetProviders.ANALOG }
        }
        shadowOf(manager).setAllowedToBindAppWidgets(true)
    }

    @After
    fun close() {
        WidgetEntryPoint.override = null
        db.close()
    }

    /** What the launcher has after the restore: [ids] bound to the analog provider. */
    private fun launcherHas(vararg ids: Int) =
        ids.forEach { assertTrue(manager.bindAppWidgetIdIfAllowed(it, analog)) }

    private suspend fun stateOf(id: Int) =
        WidgetState.of(id, repo.instance(id), ClockAnalog.DEFINITION_ID)

    @Test
    fun widgetsComeBackUnderTheirNewIdsWithTheirLook() = runBlocking {
        repo.createFromChoice(3, "p", "2x2", ClockAnalog.DEFINITION_ID, ivory, "{}")
        repo.createFromChoice(4, "p", "2x2", ClockAnalog.DEFINITION_ID, indigo, "{}")
        val keys = listOf(stateOf(3).instanceKey, stateOf(4).instanceKey)
        // New ids overlap the old ones (4 is both an old and a new id), as on a real restore.
        launcherHas(4, 9)

        // Drawn before the remap: the new id has no row yet, so the set-up note shows.
        assertFalse(stateOf(9).claimed)

        WidgetLifecycleWorker.handle(
            app,
            WidgetLifecycleWorker.restoredData(intArrayOf(3, 4), intArrayOf(4, 9))
        )

        val first = stateOf(4)
        val second = stateOf(9)
        assertTrue(first.claimed && second.claimed)
        assertEquals(FabricChoice.decode(ivory), first.choice)
        assertEquals(FabricChoice.decode(indigo), second.choice)
        // The per-instance texture offset follows the row, not the appWidgetId.
        assertEquals(keys, listOf(first.instanceKey, second.instanceKey))
        assertNull(repo.instance(3))
    }

    @Test
    fun aWidgetTheLauncherDidNotBringBackIsOrphaned() = runBlocking {
        repo.createFromChoice(1, "p", "2x2", ClockAnalog.DEFINITION_ID, ivory, "{}")
        repo.createFromChoice(2, "p", "2x2", ClockAnalog.DEFINITION_ID, indigo, "{}")
        launcherHas(21)

        WidgetLifecycleWorker.handle(
            app,
            WidgetLifecycleWorker.restoredData(intArrayOf(1, 2), intArrayOf(21, 22))
        )

        assertEquals(WidgetStatus.ACTIVE, repo.instance(21)?.instance?.status)
        assertEquals(WidgetStatus.ORPHANED, repo.instance(22)?.instance?.status)
        assertFalse(stateOf(22).claimed)
    }

    @Test
    fun appDataRestoredWithoutItsWidgetsIsOrphanedByMaintenance() = runBlocking {
        // Reinstall on the same phone: the database comes back from the backup, but uninstalling
        // removed the widgets, so the launcher has none of them and sends no onRestored.
        repo.createFromChoice(5, "p", "2x2", ClockAnalog.DEFINITION_ID, ivory, "{}")
        launcherHas(30)
        repo.createFromChoice(30, "p", "2x2", ClockAnalog.DEFINITION_ID, indigo, "{}")

        val lifecycle = WidgetLifecycle(repo, FabricRenderer(FabricEngine()), emptyList())
        val result = lifecycle.maintain(WidgetLifecycleWorker.liveIds(app))

        assertTrue(result.reconciled)
        assertEquals(WidgetStatus.ORPHANED, repo.instance(5)?.instance?.status)
        assertEquals(WidgetStatus.ACTIVE, repo.instance(30)?.instance?.status)
    }
}
