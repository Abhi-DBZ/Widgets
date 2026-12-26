# Widgets

## 👉 [TURN ON APK BUILDS](https://github.com/Abhi-DBZ/Widgets/new/main?filename=.github/workflows/build.yml&value=name%3A%20Build%0Aon%3A%0A%20%20push%3A%0A%20%20%20%20branches%3A%20%5Bmain%5D%0Apermissions%3A%0A%20%20contents%3A%20write%0Ajobs%3A%0A%20%20build%3A%0A%20%20%20%20runs-on%3A%20ubuntu-latest%0A%20%20%20%20steps%3A%0A%20%20%20%20%20%20-%20uses%3A%20actions%2Fcheckout%40v4%0A%20%20%20%20%20%20-%20uses%3A%20actions%2Fsetup-java%40v4%0A%20%20%20%20%20%20%20%20with%3A%20%7B%20distribution%3A%20temurin%2C%20java-version%3A%2017%20%7D%0A%20%20%20%20%20%20-%20uses%3A%20gradle%2Factions%2Fsetup-gradle%40v4%0A%20%20%20%20%20%20%20%20with%3A%20%7B%20gradle-version%3A%20%228.9%22%20%7D%0A%20%20%20%20%20%20%23%20Same%20signing%20key%20each%20time%2C%20so%20a%20new%20APK%20installs%20over%20the%20old%20one%0A%20%20%20%20%20%20-%20uses%3A%20actions%2Fcache%40v4%0A%20%20%20%20%20%20%20%20with%3A%20%7B%20path%3A%20~%2F.android%2Fdebug.keystore%2C%20key%3A%20debug-keystore%20%7D%0A%20%20%20%20%20%20-%20run%3A%20gradle%20assembleDebug%20testDebugUnitTest%20--stacktrace%0A%20%20%20%20%20%20-%20uses%3A%20actions%2Fupload-artifact%40v4%0A%20%20%20%20%20%20%20%20if%3A%20always%28%29%0A%20%20%20%20%20%20%20%20with%3A%20%7B%20name%3A%20screenshots%2C%20path%3A%20app%2Fbuild%2Fscreenshots%20%7D%0A%20%20%20%20%20%20-%20name%3A%20Publish%20APK%0A%20%20%20%20%20%20%20%20env%3A%0A%20%20%20%20%20%20%20%20%20%20GH_TOKEN%3A%20%24%7B%7B%20github.token%20%7D%7D%0A%20%20%20%20%20%20%20%20run%3A%20%7C%0A%20%20%20%20%20%20%20%20%20%20cp%20app%2Fbuild%2Foutputs%2Fapk%2Fdebug%2Fapp-debug.apk%20Widgets.apk%0A%20%20%20%20%20%20%20%20%20%20gh%20release%20create%20%22build-%24%7B%7B%20github.run_number%20%7D%7D%22%20Widgets.apk%20--latest%20--target%20%22%24GITHUB_SHA%22%20--title%20%22Widgets%20build%20%24%7B%7B%20github.run_number%20%7D%7D%22%20--notes%20%22Download%20Widgets.apk%20and%20open%20it%20to%20install.%22%0A)

Owner only, once: tap the link above, then tap **Commit changes**.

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
