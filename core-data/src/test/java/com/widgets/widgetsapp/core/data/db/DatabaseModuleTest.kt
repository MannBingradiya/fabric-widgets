package com.widgets.widgetsapp.core.data.db

import com.widgets.widgetsapp.core.data.config.ConfigJson
import com.widgets.widgetsapp.core.data.repo.TimeSource
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseModuleTest {
    @Test
    fun providesDatabaseAndDaos() {
        val db = DatabaseModule.database(RuntimeEnvironment.getApplication())
        try {
            assertNotNull(DatabaseModule.widgetDao(db))
            assertNotNull(DatabaseModule.pendingDao(db))
            assertNotNull(DatabaseModule.favoriteDao(db))
            assertNotNull(DatabaseModule.presetDao(db))
            assertNotNull(DatabaseModule.weatherDao(db))
        } finally {
            db.close()
        }
    }

    @Test
    fun providesSystemTimeAndConfigJson() {
        val before = System.currentTimeMillis()
        assertTrue(DatabaseModule.timeSource().now() >= before)
        assertSame(TimeSource.SYSTEM, DatabaseModule.timeSource())
        assertSame(ConfigJson.default, DatabaseModule.json())
    }
}
