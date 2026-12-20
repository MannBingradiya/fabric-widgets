package com.widgets.widgetsapp.spike.pin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PendingPlacementsTest {
    private var now = 1_000L
    private val store = PendingPlacements(clock = { now })

    @Test
    fun freshRowIsClaimedOnce() {
        store.save("s4", "ivory")
        assertEquals("ivory", store.claim("s4")?.definitionId)
        assertNull(store.claim("s4"))
    }

    @Test
    fun rowExpiresAfterTwoMinutes() {
        store.save("s4", "ivory")
        now += PendingPlacements.TTL_MS
        assertNull(store.claim("s4"))
    }

    @Test
    fun rowIsStillFreshJustBeforeExpiry() {
        store.save("s4", "ivory")
        now += PendingPlacements.TTL_MS - 1
        assertEquals("ivory", store.claim("s4")?.definitionId)
    }

    @Test
    fun newestFreshRowWins() {
        store.save("s4", "ivory")
        now += 10
        store.save("s4", "indigo")
        assertEquals("indigo", store.claim("s4")?.definitionId)
        assertEquals("ivory", store.claim("s4")?.definitionId)
    }

    @Test
    fun sameTimestampPrefersLaterSave() {
        store.save("s4", "ivory")
        store.save("s4", "char")
        assertEquals("char", store.claim("s4")?.definitionId)
    }

    @Test
    fun otherProviderIsIgnored() {
        store.save("s1", "clock")
        assertNull(store.claim("s4"))
    }

    @Test
    fun purgeRemovesOnlyExpiredRows() {
        store.save("s4", "old")
        now += PendingPlacements.TTL_MS
        store.save("s4", "new")
        assertEquals(1, store.purgeExpired())
        assertEquals("new", store.claim("s4")?.definitionId)
    }
}
