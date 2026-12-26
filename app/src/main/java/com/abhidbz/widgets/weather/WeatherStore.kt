package com.abhidbz.widgets.weather

import android.content.Context
import androidx.core.content.edit
import com.abhidbz.widgets.Design
import org.json.JSONObject

data class WidgetSettings(
    val title: String = Design.WEATHER.defaultTitle,
    val city: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val fahrenheit: Boolean = true,
    val darkBackground: Boolean = false,
)

/** Always metric; converted when drawn. */
data class Weather(
    val celsius: Double,
    val humidity: Int,
    val windKmh: Double,
    val code: Int,
    val isDay: Boolean,
    val aqi: Int?,
    val fetchedAt: Long,
)

/** Settings and last known weather, separately for each placed widget. */
class WeatherStore(context: Context) {
    private val prefs = context.getSharedPreferences("weather_widget", Context.MODE_PRIVATE)

    fun settings(id: Int, design: Design = Design.WEATHER): WidgetSettings {
        val j = JSONObject(prefs.getString("settings_$id", null) ?: return WidgetSettings(title = design.defaultTitle))
        return WidgetSettings(
            j.getString("title"), j.getString("city"), j.getDouble("lat"), j.getDouble("lon"),
            j.getBoolean("fahrenheit"), j.getBoolean("dark"),
        )
    }

    fun saveSettings(id: Int, s: WidgetSettings) {
        val old = settings(id)
        prefs.edit {
            putString("settings_$id", JSONObject()
                .put("title", s.title).put("city", s.city)
                .put("lat", s.latitude).put("lon", s.longitude)
                .put("fahrenheit", s.fahrenheit).put("dark", s.darkBackground).toString())
            if (old.latitude != s.latitude || old.longitude != s.longitude) remove("weather_$id")
        }
    }

    fun weather(id: Int): Weather? {
        val j = JSONObject(prefs.getString("weather_$id", null) ?: return null)
        return Weather(
            j.getDouble("c"), j.getInt("humidity"), j.getDouble("wind"), j.getInt("code"),
            j.getBoolean("day"), if (j.has("aqi")) j.getInt("aqi") else null, j.getLong("at"),
        )
    }

    fun saveWeather(id: Int, w: Weather) = prefs.edit {
        putString("weather_$id", JSONObject()
            .put("c", w.celsius).put("humidity", w.humidity).put("wind", w.windKmh)
            .put("code", w.code).put("day", w.isDay).putOpt("aqi", w.aqi).put("at", w.fetchedAt)
            .toString())
    }

    fun remove(id: Int) = prefs.edit { remove("settings_$id"); remove("weather_$id") }
}
