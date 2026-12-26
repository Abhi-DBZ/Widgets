# Widgets

An Android app that holds home screen widgets. Android 8.0 or newer.

The app shows each widget in the grid sizes it comes in. Pick a size, see how it fits, and add it.

## Minimal: Weather and battery

![Preview](app/src/main/res/drawable-nodpi/preview_weather.png)

- **Title:** any text you like. Tap the widget to change it.
- **Date and time, temperature, humidity, wind, air quality** for the city you enter.
- **Slider:** battery level.
- °F/mph or °C/km/h, transparent or dark background.
- **Sizes:** 4×2, 4×3, 5×2, 5×3.

Weather comes from [Open-Meteo](https://open-meteo.com), without an API key. Battery and
greeting refresh about every 15 minutes, weather about every 30.

## Minimal: Google, clock and weather

![Preview](app/src/main/res/drawable-nodpi/preview_search.png)

- **Left half** opens Google, **right half** edits the widget. The label can be any text.
- **Sizes:** 4×1, 4×2, 5×1, 5×2.

## Install

Download [Widgets.apk](https://github.com/Abhi-DBZ/Widgets/releases/latest/download/Widgets.apk) and open it.
Every push to `main` builds and publishes a new one.

## Add another widget

Add its drawing to `WeatherRenderer.kt` and its grid sizes to `Catalog.kt`. Each size needs a provider
class, a receiver in `AndroidManifest.xml` and an info file in `res/xml`; a test checks that they agree.

The fonts are Montserrat and Manrope, under the SIL Open Font License (`licenses/`).
