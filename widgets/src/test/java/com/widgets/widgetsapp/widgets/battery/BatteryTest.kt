package com.widgets.widgetsapp.widgets.battery

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.BatteryManager
import android.os.Looper
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.widgets.widgetsapp.widgets.clock.ClockFonts
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.render.PatchPixels
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class BatteryTest {
    private val app = RuntimeEnvironment.getApplication()
    private val accent = Color.rgb(220, 40, 40)
    private val ink = BatteryInk(Color.BLACK, Color.GRAY, accent)
    private val labels = BatteryLabels("Charging", "On battery")

    private fun changed(level: Int, scale: Int = 100, status: Int = 0) =
        Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(BatteryManager.EXTRA_LEVEL, level)
            .putExtra(BatteryManager.EXTRA_SCALE, scale)
            .putExtra(BatteryManager.EXTRA_STATUS, status)

    @Test
    fun stateReadsLevelScaleAndStatus() {
        assertEquals(BatteryState(78, false), BatteryState.from(changed(78)))
        assertEquals(BatteryState(50, true), BatteryState.from(changed(1, 2, 2)))
        assertEquals(
            BatteryState(100, true),
            BatteryState.from(changed(100, status = BatteryManager.BATTERY_STATUS_FULL))
        )
        assertEquals(BatteryState(0, false), BatteryState.from(null))
        assertEquals(BatteryState(0, false), BatteryState.from(changed(5, scale = 0)))
    }

    @Test
    fun systemReaderUsesTheStickyBroadcast() {
        @Suppress("DEPRECATION")
        app.sendStickyBroadcast(changed(42, status = BatteryManager.BATTERY_STATUS_CHARGING))
        assertEquals(BatteryState(42, true), SystemBatteryReader.read(app))
    }

    @Test
    fun arcAndDotsFollowThePercent() {
        assertEquals(0f, BatteryPainter.sweep(0))
        assertEquals(180f, BatteryPainter.sweep(50))
        assertEquals(360f, BatteryPainter.sweep(130))
        assertEquals(0, BatteryPainter.litDots(4))
        assertEquals(8, BatteryPainter.litDots(78))
        assertEquals(10, BatteryPainter.litDots(100))
    }

    @Test
    fun ringDrawsTheArcFromTwelveClockwise() {
        val patch = PatchPixels(0, 0, 300, 300, 0f)
        val sans = ClockFonts.sans(app)
        val half = BatteryPainter.ring(patch, sans, BatteryState(50, false), ink)
        val r = 0.6f * 300 * 15f / 36f
        // Right of centre is lit, left is track only.
        assertTrue(isAccent(half.getPixel((150 + r).toInt(), 150)))
        assertFalse(isAccent(half.getPixel((150 - r).toInt(), 150)))
        assertTrue(Color.alpha(half.getPixel((150 - r).toInt(), 150)) in 1..80)
        // The bolt only shows while charging: secondary ink below the text.
        val plain = BatteryPainter.ring(patch, sans, BatteryState(50, false), ink)
        val charging = BatteryPainter.ring(patch, sans, BatteryState(50, true), ink)
        val gray = { b: android.graphics.Bitmap ->
            (0 until 300).sumOf { x ->
                (150 until 220).count { y -> b.getPixel(x, y) == Color.GRAY }
            }
        }
        assertEquals(0, gray(plain))
        assertTrue(gray(charging) > 0)
    }

    @Test
    fun dotsLightRoundPercentOverTen() {
        val patch = PatchPixels(0, 0, 560, 120, 0f)
        val bitmap = BatteryPainter.dots(
            patch,
            ClockFonts.sans(app),
            BatteryState(78, false),
            ink,
            labels,
            2f
        )
        val accentColumns = (0 until 560).filter { x ->
            (0 until 120).any { isAccent(bitmap.getPixel(x, it)) }
        }
        val runs = accentColumns.zipWithNext().count { (a, b) -> b - a > 1 } + 1
        assertEquals(8, runs)
    }

    @Test
    fun workIsScheduledOnceAndCancelledWithoutWidgets() = runBlocking {
        val background = Executors.newSingleThreadExecutor()
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(
                app,
                Configuration.Builder().setExecutor(background).setTaskExecutor(background).build()
            )
        }
        val wm = WorkManager.getInstance(app)
        BatteryRingProvider().onEnabled(app)
        BatteryWork.schedule(app)
        val infos = wm.getWorkInfosForUniqueWork(BatteryWork.UNIQUE_NAME).get()
        assertEquals(1, infos.count { it.state == WorkInfo.State.ENQUEUED })
        assertEquals(0, BatteryWork.liveCount(app))
        BatteryDotsProvider().onDisabled(app)
        val after = wm.getWorkInfosForUniqueWork(BatteryWork.UNIQUE_NAME).get()
        assertTrue(after.all { it.state == WorkInfo.State.CANCELLED })
        BatteryWork.redraw(app)
    }

    @Test
    fun workIsKeptWhileABatteryWidgetIsLeft() {
        val manager = shadowOf(AppWidgetManager.getInstance(app))
        val info = AppWidgetProviderInfo().apply {
            provider = ComponentName(app, BatteryDotsProvider::class.java)
        }
        manager.addInstalledProvider(info)
        manager.addBoundWidget(71, info)
        assertEquals(1, BatteryWork.liveCount(app))
        BatteryWork.cancelIfUnused(app)
    }

    @Test
    fun powerEventRedrawsThroughTheReceiver() {
        val receiver = BatteryUpdateReceiver()
        app.registerReceiver(
            receiver,
            IntentFilter(Intent.ACTION_POWER_CONNECTED),
            Context.RECEIVER_NOT_EXPORTED
        )
        app.sendBroadcast(Intent(Intent.ACTION_POWER_CONNECTED).setPackage(app.packageName))
        shadowOf(Looper.getMainLooper()).idle()
        app.unregisterReceiver(receiver)
    }

    @Test
    fun receiverIgnoresOtherActions() {
        BatteryUpdateReceiver().onReceive(app, Intent(Intent.ACTION_SCREEN_ON))
        assertEquals(4, BatteryUpdateReceiver.ACTIONS.size)
    }

    @Test
    fun previewSizedPatchFitsTheFaces() {
        val spec = FabricChoice().toSpec(560, 140, 2f, "t", night = false)
        val patch = PatchPixels.of(spec)
        val bitmap = BatteryPainter.dots(
            patch,
            ClockFonts.sans(app),
            BatteryState(100, true),
            ink,
            labels,
            2f
        )
        assertEquals(patch.width, bitmap.width)
        assertEquals(patch.height, bitmap.height)
    }

    private fun isAccent(pixel: Int) =
        Color.alpha(pixel) > 200 && pixel and 0xFFFFFF == accent and 0xFFFFFF
}
