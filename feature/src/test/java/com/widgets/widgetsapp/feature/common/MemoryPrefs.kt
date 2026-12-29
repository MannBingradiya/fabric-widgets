package com.widgets.widgetsapp.feature.common

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.widgets.widgetsapp.core.data.billing.EntitlementStore
import com.widgets.widgetsapp.core.data.billing.FakeProPurchases
import com.widgets.widgetsapp.core.data.billing.ProUnlock
import kotlinx.coroutines.flow.MutableStateFlow

/** Preferences in memory, for the entitlement store in tests. */
class MemoryPrefs : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())

    override suspend fun updateData(
        transform: suspend (t: Preferences) -> Preferences
    ): Preferences = transform(data.value).also { data.value = it }
}

/** A [ProUnlock] on the debug fake store (Free until a purchase) and an in-memory cache. */
fun testUnlock(purchases: FakeProPurchases = FakeProPurchases()) =
    ProUnlock(purchases, EntitlementStore(MemoryPrefs()))
