package com.widgets.widgetsapp.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** #152: the permission states that drive the "Use my location" switch. */
class LocationAccessTest {
    @Test
    fun grantedWinsOverEverything() {
        assertEquals(
            LocationAccess.GRANTED,
            LocationAccess.of(true, asked = true, showRationale = false)
        )
    }

    @Test
    fun neverAskedOrDeniedOnceMeansAsk() {
        assertEquals(
            LocationAccess.ASK,
            LocationAccess.of(false, asked = false, showRationale = false)
        )
        assertEquals(
            LocationAccess.ASK,
            LocationAccess.of(false, asked = true, showRationale = true)
        )
    }

    @Test
    fun askedWithNoRationaleMeansBlocked() {
        assertEquals(
            LocationAccess.BLOCKED,
            LocationAccess.of(false, asked = true, showRationale = false)
        )
    }
}
