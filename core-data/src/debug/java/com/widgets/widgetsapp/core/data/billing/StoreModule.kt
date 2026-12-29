package com.widgets.widgetsapp.core.data.billing

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Debug builds only (#160): a fake store, so the Paywall and the Pro gates can be checked on a phone
 * before Google Play Billing exists (M1b). Release builds bind [UnavailableProPurchases].
 */
@Module
@InstallIn(SingletonComponent::class)
object StoreModule {
    @Provides
    @Singleton
    fun purchases(): ProPurchases = FakeProPurchases()
}

/**
 * A store in memory: the next purchase gives what [nextPurchase] chose (unlocked by default), and a
 * restore finds the purchase while it is owned. Ownership lives only while the process does; the
 * cached [ProState] is what the app reads.
 */
class FakeProPurchases :
    ProPurchases,
    ProTesting {
    @Volatile private var next = PurchaseResult.UNLOCKED

    @Volatile private var owned = false

    override val available = true
    override val testing: ProTesting get() = this

    override suspend fun purchase(): PurchaseResult {
        val result = next
        if (result == PurchaseResult.UNLOCKED) owned = true
        return result
    }

    override suspend fun restore(): PurchaseResult =
        if (owned) PurchaseResult.UNLOCKED else PurchaseResult.NOTHING_TO_RESTORE

    override fun nextPurchase(result: PurchaseResult) {
        next = result
    }

    override fun refund() {
        owned = false
    }
}
