package com.widgets.widgetsapp.widgets.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.LocalAppWidgetOptions
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.widgets.widgetsapp.core.fabric.color.ColorResolver
import com.widgets.widgetsapp.core.fabric.color.ResolvedColors
import com.widgets.widgetsapp.core.fabric.engine.FabricRenderer
import com.widgets.widgetsapp.core.fabric.engine.FabricSpec
import com.widgets.widgetsapp.core.fabric.engine.PatchShape
import com.widgets.widgetsapp.widgets.R
import com.widgets.widgetsapp.widgets.clock.ClockAnalog
import com.widgets.widgetsapp.widgets.render.MainSize
import com.widgets.widgetsapp.widgets.render.PatchPixels
import com.widgets.widgetsapp.widgets.render.SettledBake
import com.widgets.widgetsapp.widgets.render.WidgetState
import timber.log.Timber

/**
 * The baked cloth at the exact widget size (01 §5 render path) with a face on it, shared by every
 * clock widget. The cached bake or the never-blank fallback shows first; the bake and [prepare]
 * run off the main thread and replace it. [shape] is the provider's patch shape; a new [faceKey]
 * (such as a battery reading) prepares the face again; [tap] is what a claimed widget opens.
 * [prepare] gets the text colours guarded against the baked pixels (`BakeResult.colors`). A widget
 * without an instance row shows the fallback cloth and a set-up note; a tap opens set-up. Glance
 * draws one copy per launcher size; only the main size ([MainSize], #96) is baked, the others show
 * the cached bake or the fallback, with the face in the plain resolved colours. A size that is not
 * cached waits for the size to settle first ([SettledBake], #102).
 */
@Composable
internal fun <T : Any> FabricCloth(
    state: WidgetState,
    renderer: FabricRenderer,
    prepare: suspend (Context, FabricSpec, ResolvedColors) -> T,
    face: @Composable (T, FabricSpec) -> Unit,
    shape: PatchShape = PatchShape.ROUNDED_RECT,
    faceKey: Any? = null,
    tap: Intent? = null
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val night = WidgetState.isNight(context.resources.configuration)
    val density = context.resources.displayMetrics.density
    val options = LocalAppWidgetOptions.current
    val main = remember(options) { MainSize.fromOptions(options) }
    val bakeHere = MainSize.isMain(MainSize.Box(size.width.value, size.height.value), main)
    val spec = remember(size, night) {
        state.spec(size.width.value, size.height.value, density, night, shape)
    }
    var bitmap by remember(spec) { mutableStateOf(renderer.placeholder(spec)) }
    var prepared by remember(spec) { mutableStateOf<T?>(null) }
    if (state.claimed) {
        LaunchedEffect(spec, bakeHere, faceKey) {
            val colors = if (bakeHere) {
                val cached = renderer.cached(spec) != null
                // Decode this bake's tiles while the size settles (#120).
                if (!cached) renderer.prefetch(spec)
                val result = SettledBake.run(cached) { renderer.bake(spec) }
                bitmap = result.bitmap
                result.colors
            } else {
                Timber.v("cloth id=%d size %s not main: no bake", state.appWidgetId, size)
                ColorResolver.resolve(spec.normalized().colors)
            }
            prepared = prepare(context, spec, colors)
        }
    }
    val box = if (state.claimed) {
        tap?.let { GlanceModifier.fillMaxSize().clickable(actionStartActivity(it)) }
            ?: GlanceModifier.fillMaxSize()
    } else {
        GlanceModifier.fillMaxSize().clickable(actionStartActivity(setUpIntent(context, state)))
    }
    Box(modifier = box, contentAlignment = Alignment.Center) {
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = null,
            modifier = GlanceModifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds
        )
        prepared?.let { face(it, spec) }
        if (!state.claimed) {
            val ink = ColorResolver.resolve(spec.colors).ink
            Text(
                text = context.getString(R.string.widget_not_set_up),
                modifier = GlanceModifier.padding(16.dp),
                style = TextStyle(
                    color = ColorProvider(Color(ink or OPAQUE)),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            )
        }
    }
}

/** A face built as `RemoteViews` for the patch rectangle of the bake ([PatchPixels]). */
internal data class PatchFace(val patch: PatchPixels, val views: RemoteViews)

/** Places [face] over its patch: the views get exactly the patch's size and position. */
@Composable
internal fun PatchViews(face: PatchFace) {
    val density = LocalContext.current.resources.displayMetrics.density
    val p = face.patch
    Box(
        modifier = GlanceModifier.fillMaxSize()
            .padding(start = (p.left / density).dp, top = (p.top / density).dp),
        contentAlignment = Alignment.TopStart
    ) {
        AndroidRemoteViews(
            remoteViews = face.views,
            modifier = GlanceModifier.size((p.width / density).dp, (p.height / density).dp)
        )
    }
}

/** A face baked as one bitmap the size of the patch, with what TalkBack reads for it. */
internal data class PatchBitmap(val patch: PatchPixels, val bitmap: Bitmap, val description: String)

/** Places [face] over its patch. */
@Composable
internal fun PatchImage(face: PatchBitmap) {
    val density = LocalContext.current.resources.displayMetrics.density
    val p = face.patch
    Box(
        modifier = GlanceModifier.fillMaxSize()
            .padding(start = (p.left / density).dp, top = (p.top / density).dp),
        contentAlignment = Alignment.TopStart
    ) {
        Image(
            provider = ImageProvider(face.bitmap),
            contentDescription = face.description,
            modifier = GlanceModifier.size((p.width / density).dp, (p.height / density).dp),
            contentScale = ContentScale.FillBounds
        )
    }
}

/** Opens set-up for a widget that has no row (added before the pin flow finished). */
private fun setUpIntent(context: Context, state: WidgetState): Intent = Intent()
    .setComponent(ComponentName(context.packageName, ClockAnalog.CONFIGURE_ACTIVITY))
    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, state.appWidgetId)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

internal const val OPAQUE = -0x1000000
