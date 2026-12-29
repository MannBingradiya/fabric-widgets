package com.widgets.widgetsapp.core.data.billing

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BillingModuleTest {
    @Test
    fun debugBuildsGetTheFakeStoreAndStartFree(): Unit = runBlocking {
        val purchases = StoreModule.purchases()
        assertTrue(purchases is FakeProPurchases)
        val store = BillingModule.entitlementStore(RuntimeEnvironment.getApplication())
        assertEquals(ProState.FREE, BillingModule.proUnlock(purchases, store).state.first())
    }
}
