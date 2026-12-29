package com.widgets.widgetsapp.feature.paywall

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.widgets.widgetsapp.core.data.billing.ProState
import com.widgets.widgetsapp.core.data.billing.PurchaseResult
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.feature.R

/** Paywall route: connects [PaywallScreen] to [PaywallViewModel]. */
@Composable
fun PaywallRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PaywallViewModel = hiltViewModel()
) {
    val pro by viewModel.pro.collectAsState()
    val status by viewModel.status.collectAsState()
    PaywallScreen(
        pro = pro,
        status = status,
        available = viewModel.available,
        actions = PaywallActions(
            back = onBack,
            buy = viewModel::buy,
            restore = viewModel::restore,
            test = if (viewModel.testable) viewModel::test else null,
            refund = viewModel::testRefund
        ),
        modifier = modifier
    )
}

/** User actions on the Paywall; [test] is null outside debug builds. */
data class PaywallActions(
    val back: () -> Unit,
    val buy: () -> Unit,
    val restore: () -> Unit,
    val test: ((PurchaseResult) -> Unit)? = null,
    val refund: () -> Unit = {}
)

/** One-time Pro unlock and restore (04 §2). Stateless. */
@Composable
fun PaywallScreen(
    pro: ProState,
    status: PaywallStatus?,
    available: Boolean,
    actions: PaywallActions,
    modifier: Modifier = Modifier
) {
    val owned = pro == ProState.PRO
    val busy = status == PaywallStatus.WORKING
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
        TextButton(actions.back) { Text(stringResource(R.string.back)) }
        Text(stringResource(R.string.paywall_title), style = MaterialTheme.typography.headlineSmall)
        val more = FabricPresets.ALL.count { !it.free }
        listOf(
            stringResource(R.string.paywall_presets, more),
            stringResource(R.string.paywall_save),
            stringResource(R.string.paywall_once)
        ).forEach {
            Text("• $it", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyLarge)
        }
        Text(
            stringResource(statusText(owned, pro, status, available)),
            Modifier.padding(top = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            actions.buy,
            Modifier.fillMaxWidth().padding(top = 16.dp),
            enabled = available && !owned && !busy
        ) { Text(stringResource(R.string.paywall_buy)) }
        OutlinedButton(
            actions.restore,
            Modifier.fillMaxWidth().padding(top = 8.dp),
            enabled = available && !busy
        ) { Text(stringResource(R.string.paywall_restore)) }
        actions.test?.let { TestOutcomes(it, actions.refund) }
    }
}

/** Debug builds only: fake store outcomes, to check every state on a phone (#160). */
@Composable
private fun TestOutcomes(test: (PurchaseResult) -> Unit, refund: () -> Unit) {
    Text(
        stringResource(R.string.paywall_test_heading),
        Modifier.padding(top = 24.dp),
        style = MaterialTheme.typography.titleSmall
    )
    listOf(
        PurchaseResult.UNLOCKED to R.string.paywall_test_unlock,
        PurchaseResult.PENDING to R.string.paywall_test_pending,
        PurchaseResult.FAILED to R.string.paywall_test_fail
    ).forEach { (result, label) ->
        TextButton({ test(result) }) { Text(stringResource(label)) }
    }
    TextButton(refund) { Text(stringResource(R.string.paywall_test_refund)) }
}

private fun statusText(owned: Boolean, pro: ProState, status: PaywallStatus?, available: Boolean) =
    when {
        owned -> R.string.paywall_owned
        !available -> R.string.paywall_unavailable
        status == PaywallStatus.WORKING -> R.string.paywall_working
        status == PaywallStatus.FAILED -> R.string.paywall_failed
        status == PaywallStatus.CANCELLED -> R.string.paywall_cancelled
        status == PaywallStatus.UNAVAILABLE -> R.string.paywall_offline
        status == PaywallStatus.NOTHING_TO_RESTORE -> R.string.paywall_nothing
        status == PaywallStatus.PENDING || pro == ProState.PENDING -> R.string.paywall_pending
        else -> R.string.paywall_free
    }
