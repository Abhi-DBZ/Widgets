# Widgets

An Android app that holds home screen widgets. Android 8.0 or newer.

## Weather and battery

![Preview](app/src/main/res/drawable-nodpi/preview_weather.png)

- **Title:** any text you like. Tap the widget to change it.
- **Date and time, temperature, humidity, wind, air quality** for the city you enter.
- **Slider:** battery level.
- °F/mph or °C/km/h, transparent or dark background, resizable.

Weather comes from [Open-Meteo](https://open-meteo.com), without an API key. Battery and
greeting refresh about every 15 minutes, weather about every 30.

## Install

Download [Widgets.apk](https://github.com/Abhi-DBZ/Widgets/releases/latest/download/Widgets.apk) and open it.
Every push to `main` builds and publishes a new one.

## Add another widget

Create its provider in its own package, register it in `AndroidManifest.xml`, and add it to
`catalog` in `MainActivity.kt`.

The font is Montserrat, under the SIL Open Font License (`licenses/`).
