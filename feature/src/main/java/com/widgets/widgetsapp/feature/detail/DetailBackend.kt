package com.widgets.widgetsapp.feature.detail

import android.graphics.Bitmap
import com.widgets.widgetsapp.widgets.fabric.FabricChoice
import com.widgets.widgetsapp.widgets.pin.PinRequester
import com.widgets.widgetsapp.widgets.pin.PinResult
import com.widgets.widgetsapp.widgets.preview.PreviewFrame
import com.widgets.widgetsapp.widgets.preview.PreviewRenderer
import com.widgets.widgetsapp.widgets.shortcut.AppShortcutOptions
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import java.time.LocalTime
import javax.inject.Inject

/**
 * What the screens need from `:widgets`: a definition's preview and its pin request; [AppShortcutOptions]
 * is the chosen app of an `app_shortcut`.
 */
interface DetailBackend {
    suspend fun preview(
        definitionId: String,
        choice: FabricChoice,
        frame: PreviewFrame,
        time: LocalTime,
        app: AppShortcutOptions? = null
    ): Bitmap

    suspend fun pin(
        definitionId: String,
        choice: FabricChoice,
        app: AppShortcutOptions? = null
    ): PinResult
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
        time: LocalTime,
        app: AppShortcutOptions?
    ) = previews.render(definitionId, choice, frame, time, app)

    override suspend fun pin(definitionId: String, choice: FabricChoice, app: AppShortcutOptions?) =
        pins.request(definitionId, choice, app)
}

@Module
@InstallIn(ViewModelComponent::class)
interface DetailModule {
    @Binds
    fun backend(impl: WidgetDetailBackend): DetailBackend
}
