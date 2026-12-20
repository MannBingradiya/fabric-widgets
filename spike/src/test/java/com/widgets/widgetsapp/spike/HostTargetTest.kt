package com.widgets.widgetsapp.spike

import com.widgets.widgetsapp.spike.pin.S4PinWidgetReceiver
import org.junit.Assert.assertEquals
import org.junit.Test

class HostTargetTest {
    @Test
    fun missingExtraDefaultsToS2() {
        assertEquals(HostTarget.S2, HostTarget.from(null))
    }

    @Test
    fun nameIsCaseInsensitive() {
        assertEquals(HostTarget.S1, HostTarget.from("s1"))
        assertEquals(HostTarget.S1, HostTarget.from("S1"))
    }

    @Test
    fun unknownNameFallsBackToS2() {
        assertEquals(HostTarget.S2, HostTarget.from("s9"))
    }

    @Test
    fun targetsPointAtTheirReceivers() {
        assertEquals(S1ClockWidgetReceiver::class.java, HostTarget.S1.receiver)
        assertEquals(S2BakeWidgetReceiver::class.java, HostTarget.S2.receiver)
        assertEquals(S4PinWidgetReceiver::class.java, HostTarget.S4.receiver)
    }
}
