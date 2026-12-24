package com.widgets.widgetsapp.feature.detail

import android.graphics.Bitmap
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.pin.PinResult
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import java.time.LocalTime

/** Records preview and pin calls; [pinResult] is what the launcher answers. */
class FakeDetailBackend(var pinResult: PinResult = PinResult.REQUESTED) : DetailBackend {
    val previews = mutableListOf<FabricChoice>()
    val pins = mutableListOf<FabricChoice>()

    override suspend fun preview(
        choice: FabricChoice,
        frame: PreviewFrame,
        time: LocalTime
    ): Bitmap {
        previews += choice
        return Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
    }

    override suspend fun pin(choice: FabricChoice): PinResult {
        pins += choice
        return pinResult
    }
}
