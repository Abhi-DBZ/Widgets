package com.abhidbz.widgets

import android.content.Context
import android.util.Log
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Reads steps, fetches weather that is over 25 minutes old, and redraws every widget. */
class RefreshWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val store = Store(applicationContext)
        val age = System.currentTimeMillis() - (store.weather?.fetchedAt ?: 0)
        if (store.city.isNotEmpty() && age !in 0..MAX_AGE) {
            // Offline: keep showing the last known weather, the next run tries again
            try {
                store.weather = WeatherApi.fetch(store.latitude, store.longitude)
            } catch (e: Exception) {
                Log.w("RefreshWorker", "Weather not updated", e)
            }
        }
        Steps.refresh(applicationContext)
        Updater.updateAll(applicationContext)
        if (inputData.getBoolean(PERIODIC, false)) scheduleMidnight(applicationContext)
        return Result.success()
    }

    companion object {
        private const val NAME = "refresh"
        private const val PERIODIC = "periodic"
        private val MAX_AGE = TimeUnit.MINUTES.toMillis(25)

        /** 15 minutes is the shortest interval Android allows. */
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                NAME, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequest.Builder(RefreshWorker::class.java, 15, TimeUnit.MINUTES)
                    .setInputData(Data.Builder().putBoolean(PERIODIC, true).build()).build())
        }

        /** Turns the calendar and countdown over soon after the day changes. */
        private fun scheduleMidnight(context: Context) {
            val zone = ZoneId.systemDefault()
            val wait = Duration.between(ZonedDateTime.now(zone), LocalDate.now(zone).plusDays(1).atStartOfDay(zone))
            WorkManager.getInstance(context).enqueueUniqueWork("${NAME}_midnight", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequest.Builder(RefreshWorker::class.java)
                    .setInitialDelay(wait.seconds + 5, TimeUnit.SECONDS).build())
        }

        fun runNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork("${NAME}_now", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequest.Builder(RefreshWorker::class.java).build())
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
            WorkManager.getInstance(context).cancelUniqueWork("${NAME}_midnight")
        }
    }
}
