package com.widgets.widgetsapp.widgets.di

import android.content.Context
import com.widgets.widgetsapp.core.data.repo.WidgetRepository
import com.widgets.widgetsapp.core.fabric.engine.AssetTileSource
import com.widgets.widgetsapp.core.fabric.engine.FabricEngine
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.widgets.pin.PinClaimer
import com.widgets.widgetsapp.widgets.pin.WidgetRefresher
import com.widgets.widgetsapp.widgets.provider.ProviderLookup
import com.widgets.widgetsapp.widgets.provider.SystemProviderLookup
import com.widgets.widgetsapp.widgets.registry.WidgetDefinitionRegistry
import com.widgets.widgetsapp.widgets.ui.GlanceRefresher
import com.widgets.widgetsapp.widgets.weather.WeatherRefresher
import com.widgets.widgetsapp.widgets.weather.WeatherWork
import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import timber.log.Timber

/** One Fabric Engine and bitmap cache for the whole process (02 §9), and the catalogue. */
@Module
@InstallIn(SingletonComponent::class)
object WidgetsModule {
    @Provides
    @Singleton
    fun renderer(@ApplicationContext context: Context): FabricRenderer {
        Timber.i("fabric renderer created")
        return FabricRenderer(FabricEngine(AssetTileSource(context.assets)))
    }

    @Provides
    fun refresher(): WidgetRefresher = GlanceRefresher.SYSTEM

    @Provides
    fun providers(): ProviderLookup = SystemProviderLookup

    /** Queues one weather refresh when weather widgets exist (#154). */
    @Provides
    fun weatherRefresher(@ApplicationContext context: Context): WeatherRefresher =
        WeatherRefresher { WeatherWork.refreshIfPlaced(context) }

    /** The bundled catalogue (03 §4), read once on first use. */
    @Provides
    @Singleton
    fun registry(@ApplicationContext context: Context): WidgetDefinitionRegistry =
        WidgetDefinitionRegistry.load(context.assets)
}

/**
 * Widget parts that Hilt cannot inject (Glance widgets, receivers whose superclass must run
 * first, workers without a Hilt worker factory) read their dependencies here.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun repository(): WidgetRepository

    fun renderer(): FabricRenderer

    fun pinClaimer(): PinClaimer

    companion object {
        /** Tests replace this to run without the Hilt application. */
        @Volatile
        var override: WidgetEntryPoint? = null

        fun get(context: Context): WidgetEntryPoint = override
            ?: EntryPointAccessors.fromApplication(
                context.applicationContext,
                WidgetEntryPoint::class.java
            )
    }
}
