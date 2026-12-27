package com.widgets.widgetsapp.feature.shell

/** Where the tab screens can send the user. */
data class ShellNav(
    val openDetail: (definitionId: String) -> Unit,
    val openPreset: (presetId: Long) -> Unit,
    val openSettings: () -> Unit
)
