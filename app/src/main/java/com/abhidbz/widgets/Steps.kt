package com.abhidbz.widgets

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Turns the phone's counter, which runs since the last restart, into steps per day. */
data class StepLog(val counter: Long = -1, val at: Long = 0, val days: Map<Long, Int> = emptyMap()) {

    fun add(newCounter: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): StepLog {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val result = days.toMutableMap()
        fun plus(day: LocalDate, n: Long) {
            result[day.toEpochDay()] = (result[day.toEpochDay()] ?: 0) + n.toInt()
        }
        if (counter < 0) {
            plus(today, 0) // first reading: count from here
        } else {
            // A smaller number means the phone was restarted
            val new = if (newCounter >= counter) newCounter - counter else newCounter
            val midnight = today.atStartOfDay(zone).toInstant().toEpochMilli()
            if (at >= midnight || now <= at) {
                plus(today, new)
            } else {
                // Split steps taken across midnight by time
                val afterMidnight = new * (now - midnight) / (now - at)
                plus(today, afterMidnight)
                plus(Instant.ofEpochMilli(at).atZone(zone).toLocalDate(), new - afterMidnight)
            }
        }
        return StepLog(newCounter, now, result.filterKeys { it > today.toEpochDay() - 7 })
    }

    fun week(today: LocalDate) = (6L downTo 0L).map { days[today.toEpochDay() - it] ?: 0 }
}

object Steps {
    fun hasSensor(context: Context) = sensor(context) != null

    fun allowed(context: Context) = Build.VERSION.SDK_INT < 29 ||
        context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    /** Reads the counter once and stores the result. Call from a background thread. */
    fun refresh(context: Context) {
        if (!allowed(context)) return
        val sensor = sensor(context) ?: return
        val manager = context.getSystemService(SensorManager::class.java)
        val thread = HandlerThread("steps").apply { start() }
        val done = CountDownLatch(1)
        var value = -1L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                value = event.values[0].toLong()
                done.countDown()
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }
        try {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_FASTEST, Handler(thread.looper))
            if (!done.await(4, TimeUnit.SECONDS)) return
        } finally {
            manager.unregisterListener(listener)
            thread.quitSafely()
        }
        synchronized(this) {
            val store = Store(context)
            store.stepLog = store.stepLog.add(value, System.currentTimeMillis())
        }
    }

    private fun sensor(context: Context) =
        context.getSystemService(SensorManager::class.java)?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
}
