package com.widgets.widgetsapp.release

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * R1a (#166): the version comes from gradle.properties; versionCode = major * 10000 +
 * minor * 100 + patch, so it always grows with the version name.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class VersionTest {
    @Test
    fun versionCodeFollowsTheVersionName() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val (major, minor, patch) = checkNotNull(info.versionName).split(".").map { it.toInt() }
        assertEquals(major * 10000 + minor * 100 + patch, info.longVersionCode.toInt())
        assertEquals("0.9.0", info.versionName)
    }
}
