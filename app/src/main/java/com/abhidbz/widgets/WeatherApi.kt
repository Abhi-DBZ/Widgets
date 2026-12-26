package com.abhidbz.widgets

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Open-Meteo: free and needs no API key. Call from a background thread. */
object WeatherApi {
    class City(val name: String, val latitude: Double, val longitude: Double)

    fun findCity(query: String): City? {
        val q = URLEncoder.encode(query, "UTF-8")
        val hit = get("https://geocoding-api.open-meteo.com/v1/search?count=1&name=$q")
            .optJSONArray("results")?.optJSONObject(0) ?: return null
        return City(hit.getString("name"), hit.getDouble("latitude"), hit.getDouble("longitude"))
    }

    fun fetch(latitude: Double, longitude: Double): Weather {
        val place = "latitude=$latitude&longitude=$longitude"
        val all = get("https://api.open-meteo.com/v1/forecast?$place&current=" +
            "temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code,is_day" +
            "&hourly=temperature_2m,weather_code&forecast_hours=6" +
            "&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto")
        // Air quality is a separate service; the weather is still useful without it.
        val aqi = runCatching {
            get("https://air-quality-api.open-meteo.com/v1/air-quality?$place&current=us_aqi")
                .getJSONObject("current").getInt("us_aqi")
        }.getOrNull()
        return parse(all, aqi, System.currentTimeMillis())
    }

    fun parse(all: JSONObject, aqi: Int?, at: Long): Weather {
        val now = all.getJSONObject("current")
        val daily = all.getJSONObject("daily")
        val hourly = all.getJSONObject("hourly")
        val times = hourly.getJSONArray("time")
        return Weather(
            celsius = now.getDouble("temperature_2m"),
            humidity = now.getInt("relative_humidity_2m"),
            windKmh = now.getDouble("wind_speed_10m"),
            code = now.getInt("weather_code"),
            isDay = now.getInt("is_day") == 1,
            aqi = aqi,
            high = daily.getJSONArray("temperature_2m_max").getDouble(0),
            low = daily.getJSONArray("temperature_2m_min").getDouble(0),
            hours = (0 until times.length()).map {
                Hour( // times look like 2026-12-26T19:00
                    times.getString(it).substring(11, 13).toInt(),
                    hourly.getJSONArray("temperature_2m").getDouble(it),
                    hourly.getJSONArray("weather_code").getInt(it),
                )
            },
            fetchedAt = at,
        )
    }

    fun get(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        try {
            return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }
}
