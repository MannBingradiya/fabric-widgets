package com.widgets.widgetsapp.core.data.billing

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber

/** Whether the one-time Pro unlock is owned (01 §12). A pending purchase is not Pro yet. */
enum class ProState { FREE, PENDING, PRO }

/** What a purchase or restore attempt ended with. */
enum class PurchaseResult {
    /** Pro is owned now. */
    UNLOCKED,

    /** Paid with a slow method: Pro comes when the payment clears. */
    PENDING,

    /** The user backed out. */
    CANCELLED,

    /** The store answered with an error. */
    FAILED,

    /** No store in this build, or none reachable (offline, no Play). */
    UNAVAILABLE,

    /** Restore found no Pro purchase on this account. */
    NOTHING_TO_RESTORE
}

/**
 * The store side of Pro (M1a, #160). M1b puts Google Play Billing behind this; until then debug
 * builds bind a fake and release builds bind [UnavailableProPurchases], which never unlocks.
 */
interface ProPurchases {
    /** False when this build has no store to buy from. */
    val available: Boolean

    suspend fun purchase(): PurchaseResult

    suspend fun restore(): PurchaseResult

    /** Test controls in debug builds; null in release. */
    val testing: ProTesting?
}

/** Debug-only outcomes for the fake store, so every Paywall state can be checked on a phone. */
interface ProTesting {
    /** The result the next [ProPurchases.purchase] returns. */
    fun nextPurchase(result: PurchaseResult)

    /** Takes the purchase back, as a refund or a voided payment would. */
    fun refund()
}

/** Release builds until M1b: nothing to buy, nothing to restore, never Pro. */
object UnavailableProPurchases : ProPurchases {
    override val available = false
    override val testing: ProTesting? = null

    override suspend fun purchase() = PurchaseResult.UNAVAILABLE

    override suspend fun restore() = PurchaseResult.UNAVAILABLE
}

/**
 * The cached Pro state, in its own DataStore file ([FILE]) so backups can leave it out
 * (DATABASE_DESIGN §3.6: the entitlement is never restored from a backup; the store decides).
 */
class EntitlementStore(private val store: DataStore<Preferences>) {
    val state: Flow<ProState> = store.data.map { prefs ->
        prefs[STATE]?.let { saved -> ProState.entries.firstOrNull { it.name == saved } }
            ?: ProState.FREE
    }

    suspend fun set(state: ProState) {
        store.edit { it[STATE] = state.name }
        Timber.i("entitlement %s", state)
    }

    companion object {
        /** `files/datastore/entitlement.preferences_pb`; excluded in the backup rules. */
        const val FILE = "entitlement"
        private val STATE = stringPreferencesKey("pro_state")
    }
}

/**
 * Buying and restoring Pro (01 §12 steps 1–2, 5): the store's answer updates the cached state.
 * Unlocked gives Pro, pending waits, a failure or a cancel changes nothing. A restore that finds
 * nothing means Pro is not owned, so it drops to Free; settings are kept either way.
 */
class ProUnlock(private val purchases: ProPurchases, private val store: EntitlementStore) {
    val state: Flow<ProState> = store.state
    val available: Boolean get() = purchases.available
    val testing: ProTesting? get() = purchases.testing

    suspend fun buy(): PurchaseResult = purchases.purchase().also { result ->
        Timber.i("pro purchase: %s", result)
        when (result) {
            PurchaseResult.UNLOCKED -> store.set(ProState.PRO)
            PurchaseResult.PENDING -> store.set(ProState.PENDING)
            else -> Unit
        }
    }

    suspend fun restore(): PurchaseResult = purchases.restore().also { result ->
        Timber.i("pro restore: %s", result)
        when (result) {
            PurchaseResult.UNLOCKED -> store.set(ProState.PRO)
            PurchaseResult.NOTHING_TO_RESTORE -> store.set(ProState.FREE)
            else -> Unit
        }
    }

    /** A refund or void (01 §12 step 5): Pro features lock; user settings are kept. */
    suspend fun revoke() {
        Timber.i("pro revoked")
        store.set(ProState.FREE)
    }
}
