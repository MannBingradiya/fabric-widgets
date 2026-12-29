package com.widgets.widgetsapp.feature.paywall

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.widgets.widgetsapp.core.data.billing.ProState
import com.widgets.widgetsapp.core.data.billing.ProUnlock
import com.widgets.widgetsapp.core.data.billing.PurchaseResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/** What the last Paywall action is doing or did (04 §2: purchasing, pending, failed, offline). */
enum class PaywallStatus { WORKING, PENDING, FAILED, CANCELLED, UNAVAILABLE, NOTHING_TO_RESTORE }

/**
 * Paywall (04 §2, #160): buy the one-time Pro unlock, or restore it. Debug builds also offer test
 * outcomes ([ProUnlock.testing]); release builds have no store until M1b, so they say Pro is not
 * available yet.
 */
@HiltViewModel
class PaywallViewModel @Inject constructor(private val unlock: ProUnlock) : ViewModel() {
    val pro: StateFlow<ProState> = unlock.state
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProState.FREE)

    /** False in builds with no store: the buttons stay off. */
    val available: Boolean get() = unlock.available

    /** True in debug builds: the screen shows the test outcomes. */
    val testable: Boolean get() = unlock.testing != null

    private val _status = MutableStateFlow<PaywallStatus?>(null)
    val status: StateFlow<PaywallStatus?> = _status.asStateFlow()

    fun buy() = run("buy") { unlock.buy() }

    fun restore() = run("restore") { unlock.restore() }

    /** Debug only: the next purchase ends with [result], then it is bought. */
    fun test(result: PurchaseResult) {
        val testing = unlock.testing ?: return
        Timber.d("paywall test %s", result)
        testing.nextPurchase(result)
        buy()
    }

    /** Debug only: as if Google refunded the purchase (01 §12 step 5). */
    fun testRefund() {
        val testing = unlock.testing ?: return
        Timber.d("paywall test refund")
        testing.refund()
        viewModelScope.launch {
            unlock.revoke()
            _status.value = null
        }
    }

    private fun run(what: String, action: suspend () -> PurchaseResult) {
        if (_status.value == PaywallStatus.WORKING) return
        Timber.d("paywall %s", what)
        _status.value = PaywallStatus.WORKING
        viewModelScope.launch { _status.value = status(action()) }
    }

    private fun status(result: PurchaseResult): PaywallStatus? = when (result) {
        PurchaseResult.UNLOCKED -> null
        PurchaseResult.PENDING -> PaywallStatus.PENDING
        PurchaseResult.CANCELLED -> PaywallStatus.CANCELLED
        PurchaseResult.FAILED -> PaywallStatus.FAILED
        PurchaseResult.UNAVAILABLE -> PaywallStatus.UNAVAILABLE
        PurchaseResult.NOTHING_TO_RESTORE -> PaywallStatus.NOTHING_TO_RESTORE
    }
}
