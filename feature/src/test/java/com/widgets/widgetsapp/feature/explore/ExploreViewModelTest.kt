package com.widgets.widgetsapp.feature.explore

import android.os.Looper
import com.widgets.widgetsapp.feature.common.CLOCK
import com.widgets.widgetsapp.feature.common.FakeLibraryRepository
import com.widgets.widgetsapp.feature.common.definition
import com.widgets.widgetsapp.feature.common.registryOf
import com.widgets.widgetsapp.feature.detail.FakeDetailBackend
import com.widgets.widgetsapp.feature.settings.FakeSettingsRepository
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import com.widgets.widgetsapp.widgets.registry.DefinitionTier
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExploreViewModelTest {
    private val battery =
        definition(
            "bat-bat0",
            name = "Battery ring",
            category = "battery",
            tier = DefinitionTier.PRO
        )
    private val all = listOf(CLOCK, battery)
    private val library = FakeLibraryRepository()
    private val backend = FakeDetailBackend()
    private val viewModel = ExploreViewModel(
        registryOf(CLOCK, battery),
        library,
        FakeSettingsRepository(),
        backend
    ) { LocalTime.NOON }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun ids(query: ExploreQuery) = query.apply(all).map { it.id }

    @Test
    fun queryMatchesNameOrCategoryIgnoringCase() {
        assertEquals(listOf("clock-an0", "bat-bat0"), ids(ExploreQuery()))
        assertEquals(listOf("clock-an0"), ids(ExploreQuery(text = " ANALOG ")))
        assertEquals(listOf("bat-bat0"), ids(ExploreQuery(text = "batt")))
        assertTrue(ids(ExploreQuery(text = "weather")).isEmpty())
    }

    @Test
    fun queryFiltersByCategoryAndTier() {
        assertEquals(listOf("bat-bat0"), ids(ExploreQuery(category = "battery")))
        assertEquals(listOf("clock-an0"), ids(ExploreQuery(tier = TierFilter.FREE)))
        assertEquals(listOf("bat-bat0"), ids(ExploreQuery(tier = TierFilter.PRO)))
        assertTrue(ids(ExploreQuery(category = "clock", tier = TierFilter.PRO)).isEmpty())
    }

    @Test
    fun actionsUpdateTheResults() {
        assertEquals(listOf("clock", "battery"), viewModel.categories)
        viewModel.setText("ring")
        idle()
        assertEquals(listOf(battery), viewModel.results.value)
        viewModel.setText("")
        viewModel.setCategory("clock")
        idle()
        assertEquals(listOf(CLOCK), viewModel.results.value)
        viewModel.setCategory(null)
        viewModel.setTier(TierFilter.PRO)
        idle()
        assertEquals(listOf(battery), viewModel.results.value)
        assertEquals(ExploreQuery(tier = TierFilter.PRO), viewModel.query.value)
    }

    @Test
    fun favouritesToggleAndEveryCardGetsAPreview() {
        viewModel.toggleFavourite(battery.id)
        viewModel.setFrame(PreviewFrame(96f, 2f, 320, night = true))
        idle()
        assertEquals(setOf(battery.id), viewModel.favourites.value)
        assertEquals(setOf(CLOCK.id, battery.id), viewModel.previews.value.keys)
        assertEquals(2, backend.previews.size)
        assertEquals(setOf(CLOCK.id, battery.id), backend.previewIds.toSet())
    }
}
