package com.widgets.widgetsapp.core.data.billing

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Release builds (#160): no store until Google Play Billing (M1b), so Pro cannot be bought and is
 * never unlocked. The debug fake does not exist in this source set.
 */
@Module
@InstallIn(SingletonComponent::class)
object StoreModule {
    @Provides
    fun purchases(): ProPurchases = UnavailableProPurchases
}
