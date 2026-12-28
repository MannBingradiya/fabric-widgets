package com.widgets.widgetsapp.widgets.provider

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.battery.BatteryDots
import com.widgets.widgetsapp.widgets.battery.BatteryDotsProvider
import com.widgets.widgetsapp.widgets.battery.BatteryRing
import com.widgets.widgetsapp.widgets.battery.BatteryRingProvider
import com.widgets.widgetsapp.widgets.calendar.CalendarVertical
import com.widgets.widgetsapp.widgets.calendar.CalendarVerticalProvider
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.clock.ClockAnalogProvider
import com.widgets.widgetsapp.widgets.clock.ClockDigital
import com.widgets.widgetsapp.widgets.clock.ClockDigitalProvider
import com.widgets.widgetsapp.widgets.clock.ClockOval
import com.widgets.widgetsapp.widgets.clock.ClockOvalProvider
import com.widgets.widgetsapp.widgets.shortcut.AppShortcut
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutProvider
import com.widgets.widgetsapp.widgets.ui.AppShortcutWidget
import com.widgets.widgetsapp.widgets.ui.BatteryDotsWidget
import com.widgets.widgetsapp.widgets.ui.BatteryRingWidget
import com.widgets.widgetsapp.widgets.ui.CalendarVerticalWidget
import com.widgets.widgetsapp.widgets.ui.ClockAnalogWidget
import com.widgets.widgetsapp.widgets.ui.ClockDigitalWidget
import com.widgets.widgetsapp.widgets.ui.ClockOvalWidget
import com.widgets.widgetsapp.widgets.ui.WeatherForecastWidget
import com.widgets.widgetsapp.widgets.ui.WeatherNowWidget
import com.widgets.widgetsapp.widgets.weather.WeatherForecast
import com.widgets.widgetsapp.widgets.weather.WeatherForecastProvider
import com.widgets.widgetsapp.widgets.weather.WeatherNow
import com.widgets.widgetsapp.widgets.weather.WeatherNowProvider

/**
 * One launcher provider (01 §4: one per family and size class): its stored key, size class, the
 * definitions it shows (default first, used for widgets added from the system picker), its
 * receiver, its patch shape and its Glance widget.
 */
data class ProviderSpec(
    val key: String,
    val sizeClass: String,
    val definitionIds: List<String>,
    val receiver: Class<out AppWidgetProvider>,
    val shape: PatchShape = PatchShape.ROUNDED_RECT,
    val widget: () -> GlanceAppWidget
) {
    val defaultDefinition: String get() = definitionIds.first()
}

/** Every provider the app ships; the pin, claim, redraw and restore code loop over these. */
object WidgetProviders {
    val ANALOG = ProviderSpec(
        ClockAnalog.PROVIDER_KEY,
        ClockAnalog.SIZE_CLASS,
        ClockAnalog.DEFINITION_IDS,
        ClockAnalogProvider::class.java
    ) { ClockAnalogWidget() }

    val DIGITAL = ProviderSpec(
        ClockDigital.PROVIDER_KEY,
        ClockDigital.SIZE_CLASS,
        ClockDigital.DEFINITION_IDS,
        ClockDigitalProvider::class.java
    ) { ClockDigitalWidget() }

    val OVAL = ProviderSpec(
        ClockOval.PROVIDER_KEY,
        ClockOval.SIZE_CLASS,
        ClockOval.DEFINITION_IDS,
        ClockOvalProvider::class.java,
        PatchShape.PILL
    ) { ClockOvalWidget() }

    val CALENDAR_VERTICAL = ProviderSpec(
        CalendarVertical.PROVIDER_KEY,
        CalendarVertical.SIZE_CLASS,
        listOf(CalendarVertical.DEFINITION_ID),
        CalendarVerticalProvider::class.java
    ) { CalendarVerticalWidget() }

    val BATTERY_RING = ProviderSpec(
        BatteryRing.PROVIDER_KEY,
        BatteryRing.SIZE_CLASS,
        listOf(BatteryRing.DEFINITION_ID),
        BatteryRingProvider::class.java
    ) { BatteryRingWidget() }

    val BATTERY_DOTS = ProviderSpec(
        BatteryDots.PROVIDER_KEY,
        BatteryDots.SIZE_CLASS,
        listOf(BatteryDots.DEFINITION_ID),
        BatteryDotsProvider::class.java
    ) { BatteryDotsWidget() }

    val WEATHER_NOW = ProviderSpec(
        WeatherNow.PROVIDER_KEY,
        WeatherNow.SIZE_CLASS,
        listOf(WeatherNow.DEFINITION_ID),
        WeatherNowProvider::class.java
    ) { WeatherNowWidget() }

    val WEATHER_FORECAST = ProviderSpec(
        WeatherForecast.PROVIDER_KEY,
        WeatherForecast.SIZE_CLASS,
        listOf(WeatherForecast.DEFINITION_ID),
        WeatherForecastProvider::class.java
    ) { WeatherForecastWidget() }

    val APP_SHORTCUT = ProviderSpec(
        AppShortcut.PROVIDER_KEY,
        AppShortcut.SIZE_CLASS,
        listOf(AppShortcut.DEFINITION_ID),
        AppShortcutProvider::class.java
    ) { AppShortcutWidget() }

    val ALL = listOf(
        ANALOG,
        DIGITAL,
        OVAL,
        CALENDAR_VERTICAL,
        BATTERY_RING,
        BATTERY_DOTS,
        WEATHER_NOW,
        WEATHER_FORECAST,
        APP_SHORTCUT
    )

    /** The provider that shows [definitionId], or null when no provider renders it. */
    fun forDefinition(definitionId: String): ProviderSpec? =
        ALL.firstOrNull { definitionId in it.definitionIds }

    /** The provider whose receiver class is [className]. */
    fun forReceiver(className: String?): ProviderSpec? =
        ALL.firstOrNull { it.receiver.name == className }
}

/** Which provider a placed widget belongs to. */
fun interface ProviderLookup {
    fun of(context: Context, appWidgetId: Int): ProviderSpec?
}

/** [ProviderLookup] from the launcher's record of the widget. */
object SystemProviderLookup : ProviderLookup {
    override fun of(context: Context, appWidgetId: Int): ProviderSpec? =
        WidgetProviders.forReceiver(
            AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider?.className
        )
}
