package com.widgets.widgetsapp.feature.detail

import android.graphics.Bitmap
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.pin.PinResult
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import java.time.LocalTime

/** Records preview and pin calls; [pinResult] is what the launcher answers. */
class FakeDetailBackend(var pinResult: PinResult = PinResult.REQUESTED) : DetailBackend {
    val previews = mutableListOf<FabricChoice>()
    val previewIds = mutableListOf<String>()
    val pins = mutableListOf<FabricChoice>()
    val pinIds = mutableListOf<String>()
    val previewApps = mutableListOf<AppShortcutOptions?>()
    val pinApps = mutableListOf<AppShortcutOptions?>()

    override suspend fun preview(
        definitionId: String,
        choice: FabricChoice,
        frame: PreviewFrame,
        time: LocalTime,
        app: AppShortcutOptions?
    ): Bitmap {
        previewApps += app
        previewIds += definitionId
        previews += choice
        return Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
    }

    override suspend fun pin(
        definitionId: String,
        choice: FabricChoice,
        app: AppShortcutOptions?
    ): PinResult {
        pinApps += app
        pinIds += definitionId
        pins += choice
        return pinResult
    }
}
