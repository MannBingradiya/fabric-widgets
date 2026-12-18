package com.widgets.widgetsapp.logging

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import timber.log.Timber

class LogSetupTest {
    @Before
    fun setUp() = Timber.uprootAll()

    @After
    fun tearDown() = Timber.uprootAll()

    @Test
    fun debuggableBuildPlantsOneDebugTree() {
        LogSetup.plant(debuggable = true)

        assertEquals(1, Timber.treeCount)
        assertTrue(Timber.forest().single() is Timber.DebugTree)
    }

    @Test
    fun plantingTwiceKeepsOneDebugTree() {
        LogSetup.plant(debuggable = true)
        LogSetup.plant(debuggable = true)

        assertEquals(1, Timber.treeCount)
    }

    @Test
    fun releaseBuildPlantsNoTreeYet() {
        LogSetup.plant(debuggable = false)

        assertEquals(0, Timber.treeCount)
    }
}
