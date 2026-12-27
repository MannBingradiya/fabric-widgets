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

/** What the screens need from `:widgets`: a definition's preview and its pin request. */
interface DetailBackend {
    suspend fun preview(
        definitionId: String,
        choice: FabricChoice,
        frame: PreviewFrame,
        time: LocalTime
    ): Bitmap

    suspend fun pin(definitionId: String, choice: FabricChoice): PinResult
}

/** [DetailBackend] on the real preview renderer and pin flow. */
class WidgetDetailBackend @Inject constructor(
    private val previews: PreviewRenderer,
    private val pins: PinRequester
) : DetailBackend {
    override suspend fun preview(
        definitionId: String,
        choice: FabricChoice,
        frame: PreviewFrame,
        time: LocalTime
    ) = previews.render(definitionId, choice, frame, time)

    override suspend fun pin(definitionId: String, choice: FabricChoice) =
        pins.request(definitionId, choice)
}

@Module
@InstallIn(ViewModelComponent::class)
interface DetailModule {
    @Binds
    fun backend(impl: WidgetDetailBackend): DetailBackend
}
