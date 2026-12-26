package com.abhidbz.widgets.weather

import kotlin.math.roundToInt

object WeatherText {
    fun temperature(w: Weather, fahrenheit: Boolean) =
        (if (fahrenheit) w.celsius * 9 / 5 + 32 else w.celsius).roundToInt().toString()

    fun wind(w: Weather, fahrenheit: Boolean) =
        if (fahrenheit) "${(w.windKmh / 1.609344).roundToInt()}mph" else "${w.windKmh.roundToInt()}km/h"

    /** US AQI bands, shortened to fit. */
    fun air(aqi: Int?) = when {
        aqi == null -> "--"
        aqi <= 50 -> "Good"
        aqi <= 100 -> "Moderate"
        aqi <= 150 -> "Sensitive"
        aqi <= 200 -> "Unhealthy"
        aqi <= 300 -> "Very bad"
        else -> "Hazardous"
    }

    /** WMO weather codes. */
    fun condition(code: Int) = when (code) {
        0 -> "Clear Sky"
        1 -> "Few Clouds"
        2 -> "Scattered Clouds"
        3 -> "Overcast Clouds"
        45, 48 -> "Fog"
        in 51..57 -> "Drizzle"
        61, 66 -> "Light Rain"
        63 -> "Moderate Rain"
        65, 67 -> "Heavy Rain"
        in 71..77 -> "Snow"
        in 80..82 -> "Rain Showers"
        85, 86 -> "Snow Showers"
        in 95..99 -> "Thunderstorm"
        else -> "Unknown"
    }

    fun greeting(hour: Int) = when (hour) {
        in 5..11 -> "HAVE A GOOD MORNING"
        in 12..16 -> "HAVE A GOOD AFTERNOON"
        in 17..20 -> "HAVE A GOOD EVENING"
        else -> "HAVE A GOOD NIGHT"
    }
}
