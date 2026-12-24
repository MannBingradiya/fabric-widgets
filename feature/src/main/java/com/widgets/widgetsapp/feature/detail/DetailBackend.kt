package com.widgets.widgetsapp.feature.detail

import android.graphics.Bitmap
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.pin.PinRequester
import com.widgets.widgetsapp.widgets.pin.PinResult
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import com.widgets.widgetsapp.widgets.preview.PreviewRenderer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import java.time.LocalTime
import javax.inject.Inject

/** What the Detail screen needs from `:widgets`: the live preview and the pin request. */
interface DetailBackend {
    suspend fun preview(choice: FabricChoice, frame: PreviewFrame, time: LocalTime): Bitmap

    suspend fun pin(choice: FabricChoice): PinResult
}

/** [DetailBackend] on the real `clock-an0` preview renderer and pin flow. */
class WidgetDetailBackend @Inject constructor(
    private val previews: PreviewRenderer,
    private val pins: PinRequester
) : DetailBackend {
    override suspend fun preview(choice: FabricChoice, frame: PreviewFrame, time: LocalTime) =
        previews.render(choice, frame, time)

    override suspend fun pin(choice: FabricChoice) = pins.request(choice)
}

@Module
@InstallIn(ViewModelComponent::class)
interface DetailModule {
    @Binds
    fun backend(impl: WidgetDetailBackend): DetailBackend
}
