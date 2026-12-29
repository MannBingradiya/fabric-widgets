package com.widgets.widgetsapp.core.data.billing

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pro purchase states (#160): what the store answers and what the cached state becomes. */
class ProUnlockTest {
    private val prefs = MemoryPrefs()
    private val store = EntitlementStore(prefs)
    private val fake = FakeProPurchases()
    private val unlock = ProUnlock(fake, store)

    private fun state() = runBlocking { unlock.state.first() }

    @Test
    fun startsFreeAndABuyUnlocks(): Unit = runBlocking {
        assertEquals(ProState.FREE, state())
        assertTrue(unlock.available)
        assertSame(fake, unlock.testing)
        assertEquals(PurchaseResult.UNLOCKED, unlock.buy())
        assertEquals(ProState.PRO, state())
    }

    @Test
    fun pendingWaitsAndFailuresChangeNothing(): Unit = runBlocking {
        fake.nextPurchase(PurchaseResult.PENDING)
        assertEquals(PurchaseResult.PENDING, unlock.buy())
        assertEquals(ProState.PENDING, state())
        fake.nextPurchase(PurchaseResult.FAILED)
        assertEquals(PurchaseResult.FAILED, unlock.buy())
        fake.nextPurchase(PurchaseResult.CANCELLED)
        assertEquals(PurchaseResult.CANCELLED, unlock.buy())
        assertEquals(ProState.PENDING, state())
        // A pending payment is not owned, so restore finds nothing and Pro stays locked.
        assertEquals(PurchaseResult.NOTHING_TO_RESTORE, unlock.restore())
        assertEquals(ProState.FREE, state())
    }

    @Test
    fun restoreFindsAnOwnedPurchaseAndARefundLocksPro(): Unit = runBlocking {
        unlock.buy()
        store.set(ProState.FREE) // as on a fresh install: the cache is not backed up
        assertEquals(PurchaseResult.UNLOCKED, unlock.restore())
        assertEquals(ProState.PRO, state())
        fake.refund()
        unlock.revoke()
        assertEquals(ProState.FREE, state())
        assertEquals(PurchaseResult.NOTHING_TO_RESTORE, unlock.restore())
    }

    @Test
    fun releaseBuildsNeverUnlock(): Unit = runBlocking {
        val release = ProUnlock(UnavailableProPurchases, store)
        assertFalse(release.available)
        assertNull(release.testing)
        assertEquals(PurchaseResult.UNAVAILABLE, release.buy())
        assertEquals(PurchaseResult.UNAVAILABLE, release.restore())
        assertEquals(ProState.FREE, release.state.first())
    }

    @Test
    fun unknownStoredStateReadsAsFree(): Unit = runBlocking {
        prefs.data.value = mutablePreferencesOf(stringPreferencesKey("pro_state") to "GOLD")
        assertEquals(ProState.FREE, state())
    }

    @Test
    fun theCacheHasItsOwnFileForTheBackupRule() {
        assertEquals("entitlement", EntitlementStore.FILE)
    }
}

/** Preferences in memory: the file store cannot rename its temp file on Windows test machines. */
class MemoryPrefs : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(
        transform: suspend (t: Preferences) -> Preferences
    ): Preferences = transform(data.value).also { data.value = it }
}
