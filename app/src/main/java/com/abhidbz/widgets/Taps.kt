package com.abhidbz.widgets

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock

/** What a tap on a widget opens. The user can pick another app for each in the setup. */
enum class TapTarget(val label: Int) {
    WEATHER(R.string.tap_weather),
    CLOCK(R.string.tap_clock),
    CALENDAR(R.string.tap_calendar),
    STEPS(R.string.tap_steps),
    BATTERY(R.string.tap_battery),
    GOOGLE(R.string.tap_google),
}

object Taps {
    // Android has no "default weather app" or "default fitness app", so look for the usual ones
    private val weatherApps = listOf(
        "com.google.android.apps.weather", "com.sec.android.daemonapp", "com.miui.weather2",
        "com.oneplus.weather", "net.oneplus.weather", "com.coloros.weather2", "com.vivo.weather",
        "com.nothing.weather", "com.motorola.weather", "com.huawei.android.totemweather", "com.asus.weathertime",
    )
    private val fitnessApps = listOf(
        "com.google.android.apps.fitness", "com.sec.android.app.shealth", "com.mi.health", "com.xiaomi.wearable",
        "com.heytap.health.international", "com.heytap.health", "com.fitbit.FitbitMobile", "com.huawei.health",
    )

    fun target(kind: Kind) = when (kind) {
        Kind.WEATHER, Kind.SEARCH -> TapTarget.WEATHER
        Kind.DIGITAL, Kind.ANALOG -> TapTarget.CLOCK
        Kind.STEPS -> TapTarget.STEPS
        Kind.BATTERY -> TapTarget.BATTERY
        Kind.CALENDAR, Kind.COUNTDOWN -> TapTarget.CALENDAR
    }

    fun intent(context: Context, target: TapTarget): Intent {
        val store = Store(context)
        // Without its setup a widget has nothing to show, so then the setup is the useful place to land
        val setup = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_SETUP)
        val found = when {
            target == TapTarget.WEATHER && store.city.isEmpty() -> setup
            target == TapTarget.STEPS && !Steps.allowed(context) -> setup
            else -> store.tapApp(target)?.let { launch(context, it) } ?: default(context, target, store)
        }
        return (found ?: setup).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun default(context: Context, target: TapTarget, store: Store): Intent? = when (target) {
        TapTarget.WEATHER -> installed(context, weatherApps)
            ?: web("https://www.google.com/search?q=" + Uri.encode("weather ${store.city}"))
        TapTarget.STEPS -> installed(context, fitnessApps)
        TapTarget.CLOCK -> handled(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))
        TapTarget.CALENDAR -> handled(context,
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
        TapTarget.BATTERY -> handled(context, Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
        TapTarget.GOOGLE -> launch(context, "com.google.android.googlequicksearchbox")
            ?: web("https://www.google.com")
    }

    private fun web(url: String) = Intent(Intent.ACTION_VIEW, Uri.parse(url))

    private fun launch(context: Context, packageName: String) =
        context.packageManager.getLaunchIntentForPackage(packageName)

    private fun installed(context: Context, names: List<String>) = names.firstNotNullOfOrNull { launch(context, it) }

    private fun handled(context: Context, intent: Intent) =
        intent.takeIf { it.resolveActivity(context.packageManager) != null }
}
