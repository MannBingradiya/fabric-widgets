package com.widgets.widgetsapp.core.data.billing

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt bindings for Pro (M1a, #160). [ProPurchases] itself is bound per build type: a fake in
 * `src/debug`, [UnavailableProPurchases] in `src/release` (`StoreModule` in each).
 */
@Module
@InstallIn(SingletonComponent::class)
object BillingModule {
    @Provides
    @Singleton
    fun entitlementStore(@ApplicationContext context: Context): EntitlementStore = EntitlementStore(
        PreferenceDataStoreFactory.create {
            context.preferencesDataStoreFile(EntitlementStore.FILE)
        }
    )

    @Provides
    @Singleton
    fun proUnlock(purchases: ProPurchases, store: EntitlementStore): ProUnlock =
        ProUnlock(purchases, store)
}
