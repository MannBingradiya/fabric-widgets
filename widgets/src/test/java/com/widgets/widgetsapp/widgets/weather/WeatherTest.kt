package com.widgets.widgetsapp.widgets.weather

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.graphics.PointF
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.room.Room
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.widgets.widgetsapp.core.data.db.FabricDatabase
import com.widgets.widgetsapp.core.data.repo.WeatherResult
import com.widgets.widgetsapp.core.data.settings.TemperatureUnit
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.core.network.weather.RoundedLocation
import com.widgets.widgetsapp.widgets.clock.ClockFonts
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.render.PatchPixels
import com.widgets.widgetsapp.widgets.ui.weatherBitmap
import com.widgets.widgetsapp.widgets.ui.weatherFace
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import java.util.concurrent.Executors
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
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowNetworkCapabilities

/** #154: symbols, views, icons, faces, the feed and the refresh work. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherTest {
    private val app = RuntimeEnvironment.getApplication()
    private val db = Room.inMemoryDatabaseBuilder(app, FabricDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    private val labels = WeatherLabels("no place", "unavailable") { it.name }
    private val ink = WeatherInk(0xFF222222.toInt(), 0xFF666666.toInt(), 0xFF4F6D8A.toInt())
    private val today = LocalDate.EPOCH

    @Before
    fun online() {
        val manager = app.getSystemService(ConnectivityManager::class.java)
        val caps = ShadowNetworkCapabilities.newInstance()
        shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(manager).setNetworkCapabilities(manager.activeNetwork, caps)
    }

    @After
    fun tearDown() {
        WeatherEntryPoint.override = null
        db.close()
    }

    @Test
    fun metSymbolsMapToConditionsAndIcons() {
        assertEquals(Condition.CLEAR, WeatherSymbols.condition("clearsky_night"))
        assertEquals(Condition.MOSTLY_CLEAR, WeatherSymbols.condition("fair_day"))
        assertEquals(
            Condition.PARTLY_CLOUDY,
            WeatherSymbols.condition("partlycloudy_polartwilight")
        )
        assertEquals(Condition.CLOUDY, WeatherSymbols.condition("cloudy"))
        assertEquals(Condition.FOG, WeatherSymbols.condition("fog"))
        assertEquals(Condition.LIGHT_RAIN, WeatherSymbols.condition("lightrainshowers_day"))
        assertEquals(Condition.RAIN, WeatherSymbols.condition("rain"))
        assertEquals(Condition.HEAVY_RAIN, WeatherSymbols.condition("heavyrain"))
        assertEquals(Condition.SLEET, WeatherSymbols.condition("sleetshowers_night"))
        assertEquals(Condition.SNOW, WeatherSymbols.condition("heavysnow"))
        assertEquals(Condition.THUNDER, WeatherSymbols.condition("lightsleetshowersandthunder_day"))
        assertEquals(Condition.UNKNOWN, WeatherSymbols.condition("unknown"))
        assertEquals(WeatherIcon.SUN, Condition.CLEAR.icon)
        assertEquals(WeatherIcon.RAIN, Condition.THUNDER.icon)
        assertEquals(WeatherIcon.CLOUD, Condition.SNOW.icon)
    }

    @Test
    fun degreesRoundInEitherUnit() {
        assertEquals("31°", WeatherViews.degrees(30.6, TemperatureUnit.CELSIUS))
        assertEquals("-3°", WeatherViews.degrees(-2.6, TemperatureUnit.CELSIUS))
        assertEquals("88°", WeatherViews.degrees(31.0, TemperatureUnit.FAHRENHEIT))
    }

    @Test
    fun viewsCoverNoPlaceNoDataReadyAndStale() {
        val utc = ZoneOffset.UTC
        val us = Locale.US
        val fresh = WeatherResult(WeatherSample.report(today), 0L, stale = false)
        assertEquals(
            WeatherView.Message("no place"),
            WeatherViews.build(fresh, null, TemperatureUnit.CELSIUS, labels, utc, us)
        )
        assertEquals(
            WeatherView.Message("unavailable"),
            WeatherViews.build(null, "Surat", TemperatureUnit.CELSIUS, labels, utc, us)
        )
        val ready = WeatherViews.build(fresh, "Surat", TemperatureUnit.CELSIUS, labels, utc, us)
            as WeatherView.Ready
        assertEquals("31°", ready.temperature)
        assertEquals("PARTLY_CLOUDY", ready.condition)
        assertEquals(listOf("Thu", "Fri", "Sat"), ready.days.map { it.name }) // EPOCH is a Thursday
        assertEquals(DayView("Sat", WeatherIcon.RAIN, "30°", "24°"), ready.days[2])
        assertNull(ready.updatedAt)
        val stale = WeatherViews.build(
            fresh.copy(stale = true, fetchedAt = 14L * 3600 * 1000 + 5 * 60 * 1000),
            "Surat",
            TemperatureUnit.FAHRENHEIT,
            labels,
            utc,
            us
        ) as WeatherView.Ready
        assertEquals("2:05\u202FPM", stale.updatedAt)
        assertEquals("88°", stale.temperature)
    }

    @Test
    fun svgArcCentresMatchThePrototypePaths() {
        // The cloud's top arc: from (7,10) to (18.5,11.5), radius 6, small and clockwise.
        val c = WeatherIcons.arcCentre(PointF(7f, 10f), PointF(18.5f, 11.5f), 6f)
        assertEquals(12.55f, c.x, 0.01f)
        assertEquals(12.28f, c.y, 0.01f)
        // A radius too small for the chord: the centre is the chord's midpoint.
        val mid = WeatherIcons.arcCentre(PointF(0f, 0f), PointF(10f, 0f), 1f)
        assertEquals(5f, mid.x, 0.001f)
        assertEquals(0f, mid.y, 0.001f)
    }

    @Test
    fun facesDrawAtThePatchSizeAndFit() {
        assertEquals(1f, WeatherPainter.fit(100f, 50f))
        assertEquals(0.5f, WeatherPainter.fit(50f, 100f))
        assertEquals(0f, WeatherPainter.fit(-5f, 100f))
        assertEquals(1f, WeatherPainter.fit(10f, 0f))
        val sans = ClockFonts.sans(app)
        val ready = WeatherSample.view(today, labels, Locale.US) as WeatherView.Ready
        listOf(560 to 280, 120 to 120, 40 to 40).forEach { (w, h) ->
            val patch = PatchPixels.of(FabricChoice().toSpec(w, h, 2f, "t", night = false))
            listOf(
                WeatherPainter.now(patch, sans, ready, ink, 2f),
                WeatherPainter.now(patch, sans, ready.copy(updatedAt = "Updated 2:05"), ink, 2f),
                WeatherPainter.forecast(patch, sans, ready, ink, 2f),
                WeatherPainter.forecast(patch, sans, ready.copy(days = emptyList()), ink, 2f),
                WeatherPainter.message(patch, sans, "Set a city in the app", ink, 2f)
            ).forEach {
                assertEquals(patch.width, it.width)
                assertEquals(patch.height, it.height)
            }
        }
    }

    @Test
    fun theFeedLabelsTheCityOrTheDeviceAndAsksForAPlace() = runBlocking {
        val deps = FakeWeatherDeps(db)
        WeatherEntryPoint.override = deps
        assertEquals(WeatherView.Message("Getting weather…"), WeatherFeed.load(app))
        assertTrue(WeatherWork.run(app)) // fetches and stores
        assertEquals(1, deps.requests)
        val city = WeatherFeed.load(app) as WeatherView.Ready
        assertEquals("Surat", city.place)
        assertEquals("Partly cloudy", city.condition)
        deps.places.device = true
        assertEquals("My location", (WeatherFeed.load(app) as WeatherView.Ready).place)
        deps.places.place = null
        assertEquals(WeatherView.Message("Set a city in the app"), WeatherFeed.load(app))
    }

    @Test
    fun waitingMessagesSayWhy() = runBlocking {
        assertEquals(WeatherWait.NOT_SET_UP, WeatherWait.of(false, false, true))
        assertEquals(WeatherWait.OFFLINE, WeatherWait.of(true, false, true))
        assertEquals(WeatherWait.RETRYING, WeatherWait.of(true, true, true))
        assertEquals(WeatherWait.LOADING, WeatherWait.of(true, true, false))
        WeatherEntryPoint.override = FakeWeatherDeps(db, contact = "")
        assertEquals(WeatherView.Message("Weather not set up in this build"), WeatherFeed.load(app))
        val failing = FakeWeatherDeps(db, answer = FakeWeatherDeps::offline)
        WeatherEntryPoint.override = failing
        assertFalse(WeatherWork.run(app))
        assertEquals(
            WeatherView.Message("Weather unavailable. Retrying soon"),
            WeatherFeed.load(app)
        )
        failing.places.place = RoundedLocation.of(1.0, 2.0) // another place: not failed there yet
        assertEquals(WeatherView.Message("Getting weather…"), WeatherFeed.load(app))
        val manager = app.getSystemService(ConnectivityManager::class.java)
        shadowOf(manager).clearAllNetworks()
        assertEquals(
            WeatherView.Message("Offline. Weather loads when connected"),
            WeatherFeed.load(app)
        )
        assertFalse(isOnline(app))
    }

    @Test
    fun theRunReportsFailedFetchesAndSkipsWithoutAPlace() = runBlocking {
        val deps = FakeWeatherDeps(db, answer = FakeWeatherDeps::offline)
        WeatherEntryPoint.override = deps
        assertFalse(WeatherWork.run(app)) // offline, nothing stored: the worker retries
        deps.answer =
            {
                com.widgets.widgetsapp.core.network.weather.HttpResult(
                    200,
                    emptyMap(),
                    FakeWeatherDeps.BODY
                )
            }
        assertTrue(WeatherWork.run(app))
        deps.now += 4L * 3600 * 1000
        deps.answer = FakeWeatherDeps::offline
        assertFalse(WeatherWork.run(app)) // stale data shown: still a failed fetch
        deps.places.place = null
        val before = deps.requests
        assertTrue(WeatherWork.run(app))
        assertEquals(before, deps.requests)
    }

    @Test
    fun facesAndPreviewsShareTheBitmapAndDescribeThemselves() = runBlocking {
        val spec = FabricChoice().toSpec(330, 330, 2f, "t", night = false)
        val colors = ColorResolver.resolve(spec.colors)
        val ready = WeatherSample.view(
            today,
            WeatherFeed.labels(app),
            Locale.US
        ) as WeatherView.Ready
        val face = weatherFace(app, WeatherNow.DEFINITION_ID, spec, colors, ready)
        assertEquals("Surat, 31°, Partly cloudy", face.description)
        val message =
            weatherFace(app, WeatherForecast.DEFINITION_ID, spec, colors, WeatherView.Message("x"))
        assertEquals("x", message.description)
        val patch = PatchPixels.of(spec)
        val stale =
            weatherBitmap(
                app,
                WeatherForecast.DEFINITION_ID,
                patch,
                colors,
                ready.copy(updatedAt = "2:05"),
                2f
            )
        assertEquals(patch.width, stale.width)
        assertEquals("Updated 2:05", WeatherFeed.updated(app, "2:05"))
        Condition.entries.forEach { assertTrue(WeatherFeed.labels(app).condition(it).isNotEmpty()) }
    }

    @Test
    fun workIsScheduledWithTheNetworkAndCancelledWithoutWidgets() = runBlocking {
        val background = Executors.newSingleThreadExecutor()
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(
                app,
                Configuration.Builder().setExecutor(background).setTaskExecutor(background).build()
            )
        }
        val periodic = WeatherWork.periodic()
        assertEquals(3_600_000L, periodic.workSpec.intervalDuration)
        assertEquals(
            androidx.work.NetworkType.CONNECTED,
            periodic.workSpec.constraints.requiredNetworkType
        )
        assertEquals(
            androidx.work.BackoffPolicy.EXPONENTIAL,
            WeatherWork.once().workSpec.backoffPolicy
        )
        val wm = WorkManager.getInstance(app)
        WeatherNowProvider().onEnabled(app)
        WeatherWork.schedule(app)
        val infos = wm.getWorkInfosForUniqueWork(WeatherWork.UNIQUE_NAME).get()
        assertEquals(1, infos.count { it.state == WorkInfo.State.ENQUEUED })
        WeatherWork.refreshIfPlaced(app) // no weather widgets: nothing new queued
        WeatherForecastProvider().onDisabled(app)
        val after = wm.getWorkInfosForUniqueWork(WeatherWork.UNIQUE_NAME).get()
        assertTrue(after.all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun workIsKeptAndRefreshedWhileAWeatherWidgetIsLeft() {
        val background = Executors.newSingleThreadExecutor()
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(
                app,
                Configuration.Builder().setExecutor(background).setTaskExecutor(background).build()
            )
        }
        val manager = shadowOf(AppWidgetManager.getInstance(app))
        val info = AppWidgetProviderInfo().apply {
            provider = ComponentName(app, WeatherForecastProvider::class.java)
        }
        manager.addInstalledProvider(info)
        manager.addBoundWidget(81, info)
        assertEquals(1, WeatherWork.liveCount(app))
        WeatherWork.cancelIfUnused(app)
        WeatherWork.refreshIfPlaced(app)
        val now = WorkManager.getInstance(app).getWorkInfosForUniqueWork(WeatherWork.NOW_NAME).get()
        assertEquals(1, now.size)
    }
}
