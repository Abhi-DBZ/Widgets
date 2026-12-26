package com.abhidbz.widgets

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Shared setup, last known data, and the choices for each placed widget. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    // ---- shared by all widgets ----

    val city get() = prefs.getString("city", null).orEmpty()
    val latitude get() = prefs.getString("lat", null)?.toDouble() ?: 0.0
    val longitude get() = prefs.getString("lon", null)?.toDouble() ?: 0.0

    fun setPlace(name: String, lat: Double, lon: Double) = prefs.edit {
        putString("city", name)
        putString("lat", "$lat")
        putString("lon", "$lon")
        remove("weather")
    }

    var fahrenheit: Boolean
        get() = prefs.getBoolean("fahrenheit", false)
        set(v) = prefs.edit { putBoolean("fahrenheit", v) }

    var clock24: Boolean
        get() = prefs.getBoolean("clock24", true)
        set(v) = prefs.edit { putBoolean("clock24", v) }

    var stepGoal: Int
        get() = prefs.getInt("goal", 10_000)
        set(v) = prefs.edit { putInt("goal", v) }

    var askedForSteps: Boolean
        get() = prefs.getBoolean("asked_steps", false)
        set(v) = prefs.edit { putBoolean("asked_steps", v) }

    /** The app a tap opens, or null for the phone's default. */
    fun tapApp(target: TapTarget): String? = prefs.getString("tap_$target", null)

    fun setTapApp(target: TapTarget, packageName: String?) = prefs.edit { putString("tap_$target", packageName) }

    var stepLog: StepLog
        get() {
            val j = JSONObject(prefs.getString("steps", null) ?: return StepLog())
            val days = j.getJSONObject("days")
            return StepLog(j.getLong("counter"), j.getLong("at"),
                days.keys().asSequence().associate { it.toLong() to days.getInt(it) })
        }
        set(v) = prefs.edit {
            putString("steps", JSONObject().put("counter", v.counter).put("at", v.at)
                .put("days", JSONObject(v.days.mapKeys { it.key.toString() })).toString())
        }

    var weather: Weather?
        get() {
            val j = JSONObject(prefs.getString("weather", null) ?: return null)
            val hours = j.getJSONArray("hours")
            return Weather(
                j.getDouble("c"), j.getInt("humidity"), j.getDouble("wind"), j.getInt("code"),
                j.getBoolean("day"), if (j.has("aqi")) j.getInt("aqi") else null,
                j.getDouble("high"), j.getDouble("low"),
                (0 until hours.length()).map {
                    val h = hours.getJSONArray(it)
                    Hour(h.getInt(0), h.getDouble(1), h.getInt(2))
                }, j.getLong("at"),
            )
        }
        set(w) = prefs.edit {
            if (w == null) remove("weather") else putString("weather", JSONObject()
                .put("c", w.celsius).put("humidity", w.humidity).put("wind", w.windKmh)
                .put("code", w.code).put("day", w.isDay).putOpt("aqi", w.aqi)
                .put("high", w.high).put("low", w.low)
                .put("hours", JSONArray(w.hours.map { JSONArray(listOf(it.hour, it.celsius, it.code)) }))
                .put("at", w.fetchedAt).toString())
        }

    // ---- one placed widget ----

    fun options(id: Int): WidgetOptions? = prefs.getString("widget_$id", null)?.let(::parse)

    fun saveOptions(id: Int, o: WidgetOptions) = prefs.edit { putString("widget_$id", write(o)) }

    fun remove(id: Int) = prefs.edit { remove("widget_$id") }

    /** Launchers don't say which design a new widget is for, so remember what was just asked for. */
    fun setPending(slot: Slot, o: WidgetOptions) = prefs.edit {
        putString("pending_$slot", write(o))
        putLong("pending_at_$slot", System.currentTimeMillis())
    }

    fun pending(slot: Slot): WidgetOptions? {
        val age = System.currentTimeMillis() - prefs.getLong("pending_at_$slot", 0)
        return if (age in 0..PENDING_MS) prefs.getString("pending_$slot", null)?.let(::parse) else null
    }

    fun clearPending(slot: Slot) = prefs.edit {
        remove("pending_$slot")
        remove("pending_at_$slot")
    }

    companion object {
        private const val PENDING_MS = 120_000L

        fun write(o: WidgetOptions) = JSONObject()
            .put("kind", o.spec.kind.name).put("style", o.spec.style.name)
            .put("title", o.title).put("dark", o.dark).put("date", o.date.toEpochDay()).toString()

        fun parse(text: String): WidgetOptions {
            val j = JSONObject(text)
            return WidgetOptions(
                Spec(Kind.valueOf(j.getString("kind")), Style.valueOf(j.getString("style"))),
                j.getString("title"), j.getBoolean("dark"), LocalDate.ofEpochDay(j.getLong("date")),
            )
        }
    }
}
