package com.widgets.widgetsapp.permissions

import android.app.Application
import android.content.pm.PackageManager
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * T1 permission test (#146): the merged manifest asks only for what 01 §10 and the user approved.
 * Approved: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_COARSE_LOCATION` (foreground only, for
 * weather), plus four that libraries add (WorkManager and androidx core): `WAKE_LOCK`,
 * `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE` and the app's own
 * `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. A new permission, from our code or a library, fails
 * here until the user approves it. Location request flows are tested with the weather work.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class PermissionAllowlistTest {
    private val app = RuntimeEnvironment.getApplication()

    private val requested: Set<String> = app.packageManager
        .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        .requestedPermissions.orEmpty()
        .toSet()

    @Test
    fun onlyApprovedPermissionsAreRequested() {
        val unapproved = requested - approved()
        assertTrue("not approved: $unapproved", unapproved.isEmpty())
    }

    @Test
    fun forbiddenPermissionsAreAbsent() {
        val present = requested intersect FORBIDDEN
        assertTrue("forbidden: $present", present.isEmpty())
    }

    @Test
    fun theManifestIsReadAndTheLibraryPermissionsAreKnown() {
        // Guards the test itself: an empty list would pass the checks above.
        assertTrue(requested.isNotEmpty())
        assertTrue("WorkManager's wake lock", "android.permission.WAKE_LOCK" in requested)
    }

    private fun approved() =
        APPROVED + "${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"

    private companion object {
        val APPROVED = setOf(
            "android.permission.INTERNET",
            "android.permission.ACCESS_NETWORK_STATE",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.WAKE_LOCK",
            "android.permission.RECEIVE_BOOT_COMPLETED",
            "android.permission.FOREGROUND_SERVICE"
        )
        val FORBIDDEN = setOf(
            "android.permission.READ_CALENDAR",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_BACKGROUND_LOCATION",
            "android.permission.QUERY_ALL_PACKAGES",
            "android.permission.POST_NOTIFICATIONS"
        )
    }
}
