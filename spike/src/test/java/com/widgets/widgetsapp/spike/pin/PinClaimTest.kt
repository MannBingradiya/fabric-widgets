package com.widgets.widgetsapp.spike.pin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinClaimTest {
    private var now = 0L
    private val pending = PendingPlacements(clock = { now })
    private val instances = mutableMapOf<Int, String>()

    @Test
    fun callbackClaimsFreshPendingRow() {
        pending.save("s4", "ivory")
        assertEquals("claimed-callback:ivory", PinClaim.onPinned(7, "s4", instances, pending))
        assertEquals("claimed-callback:ivory", instances[7])
    }

    @Test
    fun alreadyConfiguredWidgetKeepsItsConfigAndPendingRow() {
        instances[7] = "claimed:ivory"
        pending.save("s4", "indigo")
        assertNull(PinClaim.onPinned(7, "s4", instances, pending))
        assertEquals("claimed:ivory", instances[7])
        assertEquals("indigo", pending.claim("s4")?.definitionId)
    }

    @Test
    fun noPendingRowLeavesWidgetUnconfigured() {
        assertNull(PinClaim.onPinned(7, "s4", instances, pending))
        assertNull(instances[7])
    }

    @Test
    fun expiredRowIsNotClaimed() {
        pending.save("s4", "ivory")
        now += PendingPlacements.TTL_MS
        assertNull(PinClaim.onPinned(7, "s4", instances, pending))
    }
}
