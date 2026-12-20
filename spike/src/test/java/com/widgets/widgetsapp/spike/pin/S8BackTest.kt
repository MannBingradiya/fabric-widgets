package com.widgets.widgetsapp.spike.pin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class S8BackTest {
    @Test
    fun detailGoesBackToList() {
        assertEquals(S8Screen.LIST, S8Back.target(S8Screen.DETAIL))
        assertTrue(S8Back.intercepts(S8Screen.DETAIL))
    }

    @Test
    fun listLeavesBackToTheSystem() {
        assertNull(S8Back.target(S8Screen.LIST))
        assertFalse(S8Back.intercepts(S8Screen.LIST))
    }
}
