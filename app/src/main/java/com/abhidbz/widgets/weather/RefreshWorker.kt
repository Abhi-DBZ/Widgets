package com.abhidbz.widgets.weather

import android.appwidget.AppWidgetManager
import android.content.Context
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Redraws battery and greeting on each run, and fetches weather that is over 25 minutes old. */
class RefreshWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val store = WeatherStore(applicationContext)
        val manager = AppWidgetManager.getInstance(applicationContext)
        for (id in WeatherWidget.ids(applicationContext)) {
            val s = store.settings(id)
            val age = System.currentTimeMillis() - (store.weather(id)?.fetchedAt ?: 0)
            if (s.city.isNotEmpty() && age !in 0..MAX_AGE) {
                // Offline: keep showing the last known weather, the next run tries again
                try {
                    store.saveWeather(id, WeatherApi.fetch(s.latitude, s.longitude))
                } catch (e: Exception) {
                    Log.w("RefreshWorker", "Weather not updated", e)
                }
            }
            WeatherWidget.update(applicationContext, manager, id)
        }
        return Result.success()
    }

    companion object {
        private const val NAME = "weather_refresh"
        private val MAX_AGE = TimeUnit.MINUTES.toMillis(25)

        /** 15 minutes is the shortest interval Android allows. */
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequest.Builder(RefreshWorker::class.java, 15, TimeUnit.MINUTES).build())
        }

        fun runNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "${NAME}_now", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequest.Builder(RefreshWorker::class.java).build())
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }
    }
}
