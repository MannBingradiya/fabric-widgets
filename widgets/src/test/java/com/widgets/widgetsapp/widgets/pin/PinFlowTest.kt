package com.widgets.widgetsapp.widgets.pin

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.room.Room
import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.db.PendingPlacementEntity
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.widgets.battery.BatteryDots
import com.widgets.widgetsapp.widgets.calendar.CalendarOval
import com.widgets.widgetsapp.widgets.calendar.CalendarVertical
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.clock.ClockDigital
import com.widgets.widgetsapp.widgets.clock.ClockOval
import com.widgets.widgetsapp.widgets.di.WidgetEntryPoint
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import com.widgets.widgetsapp.widgets.shortcut.AppShortcut
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import kotlinx.coroutines.runBlocking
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

/** Pin flow (01 §5): request, callback claim, ConfigureActivity claim and quick-pick. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PinFlowTest {
    private val app = RuntimeEnvironment.getApplication()
    private val db = Room.inMemoryDatabaseBuilder(app, FabricDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private var now = 10_000L
    private val repo = WidgetRepository(db, db.widgetDao(), db.pendingDao()) { now }
    private val refreshed = mutableListOf<Int>()
    private val digitalIds = setOf(21, 22)
    private val unknownIds = setOf(99)
    private val claimer = PinClaimer(repo, { _: Context, id: Int -> refreshed += id }) { _, id ->
        when (id) {
            in digitalIds -> WidgetProviders.DIGITAL
            41, 42 -> WidgetProviders.OVAL
            51 -> WidgetProviders.CALENDAR_VERTICAL
            61 -> WidgetProviders.BATTERY_DOTS
            71, 72 -> WidgetProviders.APP_SHORTCUT
            in unknownIds -> null
            else -> WidgetProviders.ANALOG
        }
    }
    private val requester = PinRequester(app, repo) { now }

    @After
    fun close() {
        WidgetEntryPoint.override = null
        db.close()
    }

    private fun pinSupported(supported: Boolean) =
        shadowOf(AppWidgetManager.getInstance(app)).setRequestPinAppWidgetSupported(supported)

    @Test
    fun requestWithoutLauncherSupportSavesNothing() = runBlocking {
        pinSupported(false)
        assertEquals(
            PinResult.UNSUPPORTED,
            requester.request(ClockAnalog.DEFINITION_ID, FabricChoice())
        )
        assertNull(db.pendingDao().freshForProvider(ClockAnalog.PROVIDER_KEY, now))
    }

    @Test
    fun requestSavesAFreshPendingRowAndPurgesExpiredOnes() = runBlocking {
        pinSupported(true)
        db.pendingDao().insert(
            PendingPlacementEntity(
                providerKey = "old",
                definitionId = "x",
                fabricJson = "{}",
                configJson = "{}",
                createdAt = 0,
                expiresAt = 1
            )
        )
        val result = requester.request(ClockAnalog.DEFINITION_ID, FabricChoice(preset = "indigo"))
        assertTrue(result == PinResult.REQUESTED || result == PinResult.REFUSED)
        val row = db.pendingDao().freshForProvider(ClockAnalog.PROVIDER_KEY, now)
        assertNotNull(row)
        assertEquals(ClockAnalog.DEFINITION_ID, row!!.definitionId)
        assertEquals("indigo", FabricChoice.decode(row.fabricJson).preset)
        assertEquals(now + PinRequester.PENDING_TTL_MS, row.expiresAt)
        assertTrue(row.configJson.contains(ClockAnalog.DEFINITION_ID))
        assertNull(db.pendingDao().freshForProvider("old", 0))
    }

    @Test
    fun claimUsesThePendingRowOnceAndIsIdempotent() = runBlocking {
        pinSupported(true)
        requester.request(ClockAnalog.DEFINITION_ID, FabricChoice(preset = "char"))
        assertTrue(claimer.claim(app, 7))
        assertEquals("char", FabricChoice.decode(repo.instance(7)?.config?.fabricJson).preset)
        assertTrue(claimer.claim(app, 7))
        assertEquals(listOf(7, 7), refreshed)
        assertFalse(claimer.claim(app, 8))
    }

    @Test
    fun expiredPendingRowGoesToQuickPick() = runBlocking {
        pinSupported(true)
        requester.request(ClockAnalog.DEFINITION_ID, FabricChoice())
        now += PinRequester.PENDING_TTL_MS + 1
        assertFalse(claimer.claim(app, 7))
        assertTrue(refreshed.isEmpty())
    }

    @Test
    fun quickPickSavesTheChoice() = runBlocking {
        claimer.saveChoice(app, 9, QuickPick.OPTIONS.last().choice)
        val saved = repo.instance(9)
        assertEquals(ClockAnalog.DEFINITION_ID, saved?.instance?.definitionId)
        assertEquals(
            QuickPick.OPTIONS.last().choice,
            FabricChoice.decode(saved?.config?.fabricJson)
        )
        assertEquals(listOf(9), refreshed)
    }

    @Test
    fun quickPickOffersTheFiveFreePresets() {
        assertEquals(
            setOf("ivory", "oat", "char", "indigo", "midnight"),
            QuickPick.OPTIONS.map { it.choice.preset }.toSet()
        )
        assertEquals(5, QuickPick.OPTIONS.size)
        assertTrue(
            QuickPick.OPTIONS.all {
                it.name.isNotBlank() &&
                    it.choice.appearance == FabricChoice.SYSTEM
            }
        )
    }

    @Test
    fun callbackClaimsThroughTheEntryPoint() = runBlocking {
        WidgetEntryPoint.override = object : WidgetEntryPoint {
            override fun repository() = repo
            override fun renderer() = FabricRenderer(FabricEngine())
            override fun pinClaimer() = claimer
        }
        pinSupported(true)
        requester.request(ClockAnalog.DEFINITION_ID, FabricChoice(preset = "oat"))
        assertFalse(PinCallbackReceiver.handle(app, AppWidgetManager.INVALID_APPWIDGET_ID))
        assertTrue(PinCallbackReceiver.handle(app, 12))
        assertEquals("oat", FabricChoice.decode(repo.instance(12)?.config?.fabricJson).preset)

        // The broadcast path: onReceive hands the claim to a background coroutine.
        requester.request(ClockAnalog.DEFINITION_ID, FabricChoice(preset = "char"))
        PinCallbackReceiver().onReceive(
            app,
            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 13)
        )
        val deadline = System.currentTimeMillis() + 5_000
        while (repo.instance(13) == null && System.currentTimeMillis() < deadline) Thread.sleep(20)
        assertEquals("char", FabricChoice.decode(repo.instance(13)?.config?.fabricJson).preset)
    }

    @Test
    fun classicClockIsPinnedToTheAnalogProviderWithItsOwnId() = runBlocking {
        pinSupported(true)
        requester.request(ClockAnalog.CLASSIC_ID, FabricChoice(preset = "oat"))
        val row = checkNotNull(db.pendingDao().freshForProvider(ClockAnalog.PROVIDER_KEY, now))
        assertEquals(ClockAnalog.CLASSIC_ID, row.definitionId)
        assertTrue(row.configJson.contains(ClockAnalog.CLASSIC_ID))
    }

    @Test
    fun unknownDefinitionIsRefusedWithoutAPendingRow() = runBlocking {
        pinSupported(true)
        assertEquals(PinResult.REFUSED, requester.request("gone-0", FabricChoice()))
        assertNull(db.pendingDao().freshForProvider(ClockAnalog.PROVIDER_KEY, now))
    }

    @Test
    fun digitalClockIsClaimedByTheDigitalProvider() = runBlocking {
        pinSupported(true)
        requester.request(ClockDigital.SERIF_ID, FabricChoice(preset = "oat"))
        val row = checkNotNull(db.pendingDao().freshForProvider(ClockDigital.PROVIDER_KEY, now))
        assertEquals(ClockDigital.SERIF_ID, row.definitionId)
        // An analog widget does not take the digital pending row.
        assertFalse(claimer.claim(app, 7))
        assertTrue(claimer.claim(app, 21))
        val saved = repo.instance(21)?.instance
        assertEquals(ClockDigital.SERIF_ID, saved?.definitionId)
        assertEquals(ClockDigital.PROVIDER_KEY, saved?.providerKey)
    }

    @Test
    fun quickPickOnADigitalWidgetSavesTheDigitalDefault() = runBlocking {
        claimer.saveChoice(app, 22, QuickPick.OPTIONS.first().choice)
        assertEquals(ClockDigital.DEFINITION_ID, repo.instance(22)?.instance?.definitionId)
    }

    @Test
    fun widgetWithoutAKnownProviderIsNeitherClaimedNorSaved() = runBlocking {
        pinSupported(true)
        requester.request(ClockAnalog.DEFINITION_ID, FabricChoice())
        assertFalse(claimer.claim(app, 99))
        claimer.saveChoice(app, 99, QuickPick.OPTIONS.first().choice)
        assertNull(repo.instance(99))
        assertTrue(refreshed.isEmpty())
    }

    @Test
    fun ovalClockIsPinnedAndClaimedByTheOvalProvider() = runBlocking {
        pinSupported(true)
        requester.request(ClockOval.DEFINITION_ID, FabricChoice(preset = "char"))
        assertNotNull(db.pendingDao().freshForProvider(ClockOval.PROVIDER_KEY, now))
        assertTrue(claimer.claim(app, 41))
        val saved = repo.instance(41)?.instance
        assertEquals(ClockOval.DEFINITION_ID, saved?.definitionId)
        assertEquals(ClockOval.SIZE_CLASS, saved?.sizeClass)
    }

    @Test
    fun calendarsArePinnedToTheirProviders() = runBlocking {
        pinSupported(true)
        requester.request(CalendarVertical.DEFINITION_ID, FabricChoice())
        assertTrue(claimer.claim(app, 51))
        assertEquals(CalendarVertical.SIZE_CLASS, repo.instance(51)?.instance?.sizeClass)
        requester.request(CalendarOval.DEFINITION_ID, FabricChoice())
        assertTrue(claimer.claim(app, 42))
        val oval = repo.instance(42)?.instance
        assertEquals(CalendarOval.DEFINITION_ID, oval?.definitionId)
        assertEquals(ClockOval.PROVIDER_KEY, oval?.providerKey)
    }

    @Test
    fun batteryDotsArePinnedToTheirProvider() = runBlocking {
        pinSupported(true)
        requester.request(BatteryDots.DEFINITION_ID, FabricChoice())
        assertTrue(claimer.claim(app, 61))
        assertEquals(BatteryDots.SIZE_CLASS, repo.instance(61)?.instance?.sizeClass)
    }

    @Test
    fun appShortcutsKeepTheirAppInTheConfig() = runBlocking {
        val notes = AppShortcutOptions("com.example.notes", "com.example.notes.Main")
        pinSupported(true)
        requester.request(AppShortcut.DEFINITION_ID, FabricChoice(), notes)
        assertTrue(claimer.claim(app, 71))
        assertEquals(notes, AppShortcutOptions.fromConfig(repo.instance(71)?.config?.configJson))

        claimer.saveChoice(app, 72, FabricChoice(), notes)
        assertEquals(AppShortcut.SIZE_CLASS, repo.instance(72)?.instance?.sizeClass)
        assertEquals(notes, AppShortcutOptions.fromConfig(repo.instance(72)?.config?.configJson))
    }
}
