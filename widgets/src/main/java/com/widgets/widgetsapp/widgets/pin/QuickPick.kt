package com.widgets.widgetsapp.widgets.pin

import com.widgets.widgetsapp.core.fabric.color.Appearance
import com.widgets.widgetsapp.core.fabric.color.FabricPresets
import com.widgets.widgetsapp.widgets.fabric.FabricChoice

/** One quick-pick swatch: the stored choice, its display name and its Light base colour. */
data class QuickPickOption(val choice: FabricChoice, val name: String, val swatch: Int)

/**
 * Quick-pick for widgets added from the system picker (01 §5 step 6): the free presets
 * (03 §6), following the phone's dark theme. Pro presets come with the entitlement work.
 */
object QuickPick {
    val OPTIONS: List<QuickPickOption> = FabricPresets.ALL.filter { it.free }.map {
        QuickPickOption(FabricChoice(preset = it.key), it.name, it.colors(Appearance.LIGHT).base)
    }
}
