package com.widgets.widgetsapp.widgets.render

import android.content.res.Configuration
import com.widgets.widgetsapp.core.data.db.InstanceWithConfig
import com.widgets.widgetsapp.core.data.db.WidgetStatus
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * What one widget shows. [claimed] is false when no instance row exists yet (pin flow not
 * finished, or added from the system picker before set-up): the widget then shows the fallback
 * cloth and a set-up note. [instanceKey] seeds the per-instance texture offset; the database id
 * is used, so the look survives an appWidgetId remap after restore. [definitionId] is the stored
 * definition (which dial or layout); an unclaimed widget shows the provider's default.
 */
data class WidgetState(
    val appWidgetId: Int,
    val claimed: Boolean,
    val choice: FabricChoice,
    val instanceKey: String,
    val definitionId: String = ClockAnalog.DEFINITION_ID
) {
    /** The bake spec for the widget's size in dp on a screen of [density], in [shape]. */
    fun spec(
        widthDp: Float,
        heightDp: Float,
        density: Float,
        night: Boolean,
        shape: PatchShape = PatchShape.ROUNDED_RECT
    ): FabricSpec = choice.toSpec(
        max(1, (widthDp * density).roundToInt()),
        max(1, (heightDp * density).roundToInt()),
        density,
        instanceKey,
        night,
        shape
    )

    companion object {
        /** [defaultDefinition] is what the provider shows before the widget is claimed. */
        fun of(
            appWidgetId: Int,
            row: InstanceWithConfig?,
            defaultDefinition: String = ClockAnalog.DEFINITION_ID
        ): WidgetState {
            val active = row?.takeIf { it.instance.status == WidgetStatus.ACTIVE }
            return WidgetState(
                appWidgetId = appWidgetId,
                claimed = active != null,
                choice = FabricChoice.decode(active?.config?.fabricJson),
                instanceKey = active?.instance?.instanceId?.toString() ?: "unclaimed-$appWidgetId",
                definitionId = active?.instance?.definitionId ?: defaultDefinition
            )
        }

        fun isNight(configuration: Configuration): Boolean =
            configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
    }
}
