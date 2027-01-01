package com.widgets.widgetsapp.feature.paywall

import android.os.Looper
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.widgets.widgetsapp.core.data.billing.EntitlementStore
import com.widgets.widgetsapp.core.data.billing.FakeProPurchases
import com.widgets.widgetsapp.core.data.billing.ProPurchases
import com.widgets.widgetsapp.core.data.billing.ProState
import com.widgets.widgetsapp.core.data.billing.ProTesting
import com.widgets.widgetsapp.core.data.billing.ProUnlock
import com.widgets.widgetsapp.core.data.billing.PurchaseResult
import com.widgets.widgetsapp.core.data.billing.UnavailableProPurchases
import com.widgets.widgetsapp.core.data.settings.AppSettings
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.feature.common.FontScale
import com.widgets.widgetsapp.feature.common.LARGE_FONT
import com.widgets.widgetsapp.feature.common.MemoryPrefs
import com.widgets.widgetsapp.feature.common.SPLIT_SCREEN
import com.widgets.widgetsapp.feature.common.WIDE_SHORT
import com.widgets.widgetsapp.feature.common.assertAccessible
import com.widgets.widgetsapp.feature.common.testUnlock
import com.widgets.widgetsapp.feature.theme.SettingsTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Paywall (#160): buy, restore, every purchase state, the debug test store, release builds. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PaywallTest {
    @get:Rule
    val rule = createComposeRule()

    private val fake = FakeProPurchases()
    private val viewModel = PaywallViewModel(testUnlock(fake))
    private var backs = 0

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun show(vm: PaywallViewModel = viewModel, scale: Float = 1f) = rule.setContent {
        FontScale(scale) {
            SettingsTheme(AppSettings()) { PaywallRoute(onBack = { backs++ }, viewModel = vm) }
        }
    }

    @Test
    fun buyingUnlocksPro() {
        show()
        val more = FabricPresets.ALL.count { !it.free }
        rule.onNodeWithText("• $more more fabric presets on your home screen").assertExists()
        rule.onNodeWithText(
            "You can try every preset in the preview. Unlock Pro to add them to your home screen."
        ).assertExists()
        rule.onNodeWithText("Unlock Pro").performClick()
        rule.waitForIdle()
        assertEquals(ProState.PRO, viewModel.pro.value)
        rule.onNodeWithText("Pro unlocked. Thank you.").assertExists()
        rule.onNodeWithText("Unlock Pro").assertIsNotEnabled()
        rule.onNodeWithText("Back").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun testOutcomesShowEachState() {
        show()
        rule.onNodeWithText("Test: failed payment").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("The purchase did not go through. Nothing was charged; try again.")
            .assertExists()
        rule.onNodeWithText("Test: pending payment").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Payment pending. Pro unlocks when it clears.").assertExists()
        assertEquals(ProState.PENDING, viewModel.pro.value)
        rule.onNodeWithText("Restore purchase").performScrollTo().performClick()
        rule.waitForIdle()
        rule.onNodeWithText("No Pro purchase found on this account.").assertExists()
        rule.onNodeWithText("Test: unlock").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(ProState.PRO, viewModel.pro.value)
        rule.onNodeWithText("Test: refund").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals(ProState.FREE, viewModel.pro.value)
        rule.onNodeWithText("Unlock Pro").assertIsEnabled()
    }

    @Test
    fun cancelAndOfflineAreSaid() {
        fake.nextPurchase(PurchaseResult.CANCELLED)
        show()
        rule.onNodeWithText("Unlock Pro").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Purchase cancelled.").assertExists()
        fake.nextPurchase(PurchaseResult.UNAVAILABLE)
        rule.onNodeWithText("Unlock Pro").performClick()
        rule.waitForIdle()
        rule.onNodeWithText(
            "The store is not reachable. Check your connection and try again."
        ).assertExists()
    }

    @Test
    fun releaseBuildsSayProIsNotAvailableAndHaveNoTestStore() {
        val release = PaywallViewModel(
            ProUnlock(UnavailableProPurchases, EntitlementStore(MemoryPrefs()))
        )
        assertFalse(release.available)
        assertFalse(release.testable)
        release.test(PurchaseResult.UNLOCKED)
        release.testRefund()
        idle()
        assertEquals(ProState.FREE, release.pro.value)
        show(release)
        rule.onNodeWithText("Pro is not available yet.").assertExists()
        rule.onNodeWithText("Unlock Pro").assertIsNotEnabled()
        rule.onNodeWithText("Restore purchase").assertIsNotEnabled()
        rule.onNodeWithText("Test store (debug build only)").assertDoesNotExist()
    }

    @Test
    fun aSecondTapWhileWorkingIsIgnored() {
        assertTrue(viewModel.testable)
        val slow = SlowStore()
        val vm = PaywallViewModel(ProUnlock(slow, EntitlementStore(MemoryPrefs())))
        assertNull(vm.status.value)
        vm.buy()
        assertEquals(PaywallStatus.WORKING, vm.status.value)
        vm.restore()
        assertEquals(1, slow.calls)
        slow.answer.complete(PurchaseResult.UNLOCKED)
        idle()
        assertNull(vm.status.value)
        assertEquals(ProState.PRO, vm.pro.value)
    }

    /** A store that answers only when told to, like a purchase sheet still open. */
    private class SlowStore : ProPurchases {
        val answer = CompletableDeferred<PurchaseResult>()
        var calls = 0
        override val available = true
        override val testing: ProTesting? = null

        override suspend fun purchase(): PurchaseResult {
            calls++
            return answer.await()
        }

        override suspend fun restore(): PurchaseResult {
            calls++
            return answer.await()
        }
    }

    @Test
    fun itemsHaveLabelsAndLargeTouchTargets() {
        show(scale = 1f)
        rule.assertAccessible(rule.density.density)
    }

    @Test
    fun itemsStayAccessibleWithLargeText() {
        show(scale = LARGE_FONT)
        rule.assertAccessible(rule.density.density)
    }

    @Test
    @Config(qualifiers = SPLIT_SCREEN)
    fun itemsFitASplitScreenWindow() {
        show()
        rule.assertAccessible(rule.density.density)
    }

    @Test
    @Config(qualifiers = WIDE_SHORT)
    fun itemsFitTheWidestShortWindow() {
        show()
        rule.assertAccessible(rule.density.density)
    }
}
