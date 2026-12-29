package com.widgets.widgetsapp.widgets.weather

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.widgets.widgetsapp.core.data.repo.WeatherRepository
import com.widgets.widgetsapp.core.data.settings.SettingsRepository
import com.widgets.widgetsapp.core.data.weather.WeatherPlaceRepository
import com.widgets.widgetsapp.widgets.provider.WidgetProviders
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import timber.log.Timber

/**
 * The weather refresh (#154, user decision: hourly): fetches through [WeatherRepository] (which
 * keeps MET's cache rules) for the place in [WeatherPlaceRepository], then redraws the weather
 * widgets, which render from the cache. Runs only while a weather widget exists, on a network,
 * with exponential backoff after a failed fetch.
 */
object WeatherWork {
    const val UNIQUE_NAME = "weather-refresh"
    const val NOW_NAME = "weather-refresh-now"
    const val PERIOD_HOURS = 1L
    const val BACKOFF_MINUTES = 10L

    /** Retries after a failed fetch before the run gives up until the next period. */
    const val MAX_ATTEMPTS = 3

    val PROVIDERS get() = listOf(WidgetProviders.WEATHER_NOW, WidgetProviders.WEATHER_FORECAST)

    private val network = Constraints.Builder().setRequiredNetworkType(
        NetworkType.CONNECTED
    ).build()

    fun periodic(): PeriodicWorkRequest =
        PeriodicWorkRequestBuilder<WeatherWorker>(PERIOD_HOURS, TimeUnit.HOURS)
            .setConstraints(network)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
            .addTag(WeatherWorker::class.java.name)
            .build()

    fun once(): OneTimeWorkRequest = OneTimeWorkRequestBuilder<WeatherWorker>()
        .setConstraints(network)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
        .addTag(WeatherWorker::class.java.name)
        .build()

    /** Starts the hourly refresh (a queued one is kept) and one refresh now. */
    fun schedule(context: Context) {
        val work = WorkManager.getInstance(context)
        work.enqueueUniquePeriodicWork(UNIQUE_NAME, ExistingPeriodicWorkPolicy.KEEP, periodic())
        work.enqueueUniqueWork(NOW_NAME, ExistingWorkPolicy.REPLACE, once())
        Timber.i("weather worker scheduled every %d h", PERIOD_HOURS)
    }

    /** One refresh now (the place or the unit changed, or the app opened) when widgets exist. */
    fun refreshIfPlaced(context: Context) {
        val live = liveCount(context)
        if (live == 0) return
        WorkManager.getInstance(
            context
        ).enqueueUniqueWork(NOW_NAME, ExistingWorkPolicy.REPLACE, once())
        Timber.d("weather refresh queued for %d widgets", live)
    }

    /** Stops the refresh once no weather widget is left. */
    fun cancelIfUnused(context: Context) {
        val live = liveCount(context)
        if (live == 0) {
            WorkManager.getInstance(context).apply {
                cancelUniqueWork(UNIQUE_NAME)
                cancelUniqueWork(NOW_NAME)
            }
            Timber.i("weather worker cancelled: no weather widgets")
        } else {
            Timber.d("weather worker kept: %d weather widgets", live)
        }
    }

    fun liveCount(context: Context): Int {
        val manager = AppWidgetManager.getInstance(context)
        return PROVIDERS.sumOf { manager.getAppWidgetIds(ComponentName(context, it.receiver)).size }
    }

    suspend fun redraw(context: Context) {
        PROVIDERS.forEach { it.widget().updateAll(context) }
        Timber.d("weather widgets redrawn")
    }

    /**
     * Fetches for the current place, then redraws. Returns false when the fetch failed (the
     * worker retries); no place is not a failure (the widgets ask for one).
     */
    suspend fun run(context: Context): Boolean {
        val deps = WeatherEntryPoint.get(context)
        val place = deps.places().current()
        val fresh = place == null || deps.weather().weather(place)?.stale == false
        if (place != null) WeatherFailures.record(context, place, fresh)
        redraw(context)
        Timber.i("weather run: place=%b fresh=%b", place != null, fresh)
        return fresh
    }
}

/** Asks for a weather refresh now (the place, the switch or the unit changed; the app opened). */
fun interface WeatherRefresher {
    fun refresh()
}

/** Runs [WeatherWork.run]; a failed fetch retries with backoff up to [WeatherWork.MAX_ATTEMPTS]. */
class WeatherWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when {
        WeatherWork.run(applicationContext) -> Result.success()
        runAttemptCount + 1 >= WeatherWork.MAX_ATTEMPTS -> Result.success()
        else -> Result.retry()
    }
}

/** The weather parts the widgets and the worker read (Glance and workers have no Hilt injection). */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WeatherEntryPoint {
    fun weather(): WeatherRepository

    fun places(): WeatherPlaceRepository

    fun settings(): SettingsRepository

    companion object {
        /** Tests replace this to run without the Hilt application. */
        @Volatile
        var override: WeatherEntryPoint? = null

        fun get(context: Context): WeatherEntryPoint = override
            ?: EntryPointAccessors.fromApplication(
                context.applicationContext,
                WeatherEntryPoint::class.java
            )
    }
}
