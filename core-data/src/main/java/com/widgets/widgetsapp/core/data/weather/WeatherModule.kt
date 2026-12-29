package com.widgets.widgetsapp.core.data.weather

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

/**
 * Hilt bindings for the weather place lookups (platform geocoder and location, #152). A city is
 * looked up on the phone's geocoder first, then in the bundled city list (#156).
 */
@Module
@InstallIn(SingletonComponent::class)
object WeatherModule {
    @Provides
    fun cityGeocoder(@ApplicationContext context: Context): CityGeocoder = FallbackCityGeocoder(
        PlatformCityGeocoder(context),
        BundledCityGeocoder({ context.assets.open(BundledCityGeocoder.ASSET) })
    )

    @Provides
    fun places(impl: WeatherPlaces): WeatherPlaceRepository = impl

    @Provides
    fun deviceLocator(@ApplicationContext context: Context): DeviceLocator =
        PlatformDeviceLocator(context)
}
