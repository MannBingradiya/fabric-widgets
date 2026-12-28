package com.widgets.widgetsapp.widgets.weather

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import com.widgets.widgetsapp.widgets.provider.FabricWidgetReceiver
import com.widgets.widgetsapp.widgets.ui.WeatherForecastWidget
import com.widgets.widgetsapp.widgets.ui.WeatherNowWidget

/** Base for the weather receivers: the hourly refresh runs while one weather widget exists. */
abstract class WeatherReceiver : FabricWidgetReceiver() {
    override fun onEnabled(context: Context) {
        WeatherWork.schedule(context)
        super.onEnabled(context)
    }

    override fun onDisabled(context: Context) {
        WeatherWork.cancelIfUnused(context)
        super.onDisabled(context)
    }
}

/** Receiver for `wx-wx0` ([WeatherNow]). */
class WeatherNowProvider : WeatherReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherNowWidget()
}

/** Receiver for `wx-wx2` ([WeatherForecast]). */
class WeatherForecastProvider : WeatherReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherForecastWidget()
}
