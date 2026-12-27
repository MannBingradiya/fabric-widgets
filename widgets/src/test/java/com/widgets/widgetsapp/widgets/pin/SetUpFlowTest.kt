package com.widgets.widgetsapp.widgets.pin

import android.content.Context
import androidx.room.Room
import com.widgets.widgetsapp.core.data.config.ConfigJson
import com.widgets.widgetsapp.core.data.config.WidgetConfig
import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.db.PendingPlacementEntity
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.provider.ProviderLookup
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import com.widgets.widgetsapp.widgets.shortcut.AppShortcut
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutSetup
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * `ConfigureActivity`'s set-up paths (01 §5 steps 4 to 7), including a widget added from the
 * launcher's widget list (no pending placement), which the realme check could not exercise.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SetUpFlowTest {
    private val app = RuntimeEnvironment.getApplication()
    private val db = Room.inMemoryDatabaseBuilder(app, FabricDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private var now = 10_000L
    private val repo = WidgetRepository(db, db.widgetDao(), db.pendingDao()) { now }
    private val refreshed = mutableListOf<Int>()
    private val refresher = WidgetRefresher { _: Context, id: Int -> refreshed += id }
    private val providers = ProviderLookup { _, id ->
        if (id >= SHORTCUTS) WidgetProviders.APP_SHORTCUT else WidgetProviders.ANALOG
    }
    private val flow = SetUpFlow(
        PinClaimer(repo, refresher, providers),
        AppShortcutSetup(repo, refresher, providers) { now }
    )
    private val notes = AppShortcutOptions("com.example.notes", "com.example.notes.Main")
    private val maps = AppShortcutOptions("com.example.maps", "com.example.maps.Main")
    private val denim = FabricChoice(preset = "indigo")

    @After
    fun close() = db.close()

    private suspend fun pending(
        providerKey: String,
        definitionId: String,
        app: AppShortcutOptions?
    ) {
        repo.savePending(
            PendingPlacementEntity(
                providerKey = providerKey,
                definitionId = definitionId,
                fabricJson = FabricChoice().encode(),
                configJson = app?.configJson() ?: ConfigJson.default.encodeToString(
                    WidgetConfig.serializer(),
                    WidgetConfig(widgetId = definitionId)
                ),
                createdAt = now,
                expiresAt = now + PinRequester.PENDING_TTL_MS
            )
        )
    }

    private suspend fun storedApp(id: Int) =
        AppShortcutOptions.fromConfig(repo.instance(id)?.config?.configJson)

    @Test
    fun pinnedClockIsClaimedAndDone() = runBlocking {
        pending(ClockAnalog.PROVIDER_KEY, ClockAnalog.DEFINITION_ID, null)
        assertEquals(SetUpStep.Done, flow.start(app, 1, pickApp = false))
        assertEquals(ClockAnalog.DEFINITION_ID, repo.instance(1)?.instance?.definitionId)
    }

    @Test
    fun clockFromTheWidgetListGetsTheQuickPick() = runBlocking {
        assertEquals(SetUpStep.QuickPick, flow.start(app, 2, pickApp = false))
        assertNull(repo.instance(2))
        assertEquals(SetUpStep.Done, flow.fabricChosen(app, 2, denim))
        assertEquals("indigo", FabricChoice.decode(repo.instance(2)?.config?.fabricJson).preset)
        assertEquals(listOf(2), refreshed)
    }

    @Test
    fun shortcutFromTheWidgetListGetsTheQuickPickThenTheApp() = runBlocking {
        val id = SHORTCUTS + 1
        assertEquals(SetUpStep.QuickPick, flow.start(app, id, pickApp = false))
        val step = flow.fabricChosen(app, id, denim)
        assertEquals(SetUpStep.PickApp(denim), step)
        assertNull(repo.instance(id)) // nothing saved before the app is picked
        assertEquals(SetUpStep.Done, flow.appChosen(app, id, step as SetUpStep.PickApp, notes))
        assertEquals(AppShortcut.SIZE_CLASS, repo.instance(id)?.instance?.sizeClass)
        assertEquals("indigo", FabricChoice.decode(repo.instance(id)?.config?.fabricJson).preset)
        assertEquals(notes, storedApp(id))
    }

    @Test
    fun pinnedShortcutWithAnAppIsDoneUnlessATapAsksForThePicker() = runBlocking {
        pending(AppShortcut.PROVIDER_KEY, AppShortcut.DEFINITION_ID, notes)
        val id = SHORTCUTS + 2
        assertEquals(SetUpStep.Done, flow.start(app, id, pickApp = false))
        assertEquals(notes, storedApp(id))

        val step = flow.start(app, id, pickApp = true)
        assertEquals(SetUpStep.PickApp(null), step)
        assertEquals(SetUpStep.Done, flow.appChosen(app, id, step as SetUpStep.PickApp, maps))
        assertEquals(maps, storedApp(id))
    }

    @Test
    fun pinnedShortcutWithoutAnAppGetsThePicker() = runBlocking {
        pending(AppShortcut.PROVIDER_KEY, AppShortcut.DEFINITION_ID, null)
        assertEquals(SetUpStep.PickApp(null), flow.start(app, SHORTCUTS + 3, pickApp = false))
    }

    private companion object {
        const val SHORTCUTS = 100
    }
}
