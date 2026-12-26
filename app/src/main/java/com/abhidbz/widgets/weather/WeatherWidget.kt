package com.abhidbz.widgets.weather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import com.abhidbz.widgets.Catalog
import com.abhidbz.widgets.Design
import com.abhidbz.widgets.R
import java.util.Calendar
import kotlin.math.min

// One provider per grid size. WeatherWidget is 4x3 and keeps its first name,
// so widgets that are already on a home screen survive the update.
class WeatherWidget : BaseWidget()
class Weather4x2 : BaseWidget()
class Weather5x2 : BaseWidget()
class Weather5x3 : BaseWidget()
class Search4x1 : BaseWidget()
class Search4x2 : BaseWidget()
class Search5x1 : BaseWidget()
class Search5x2 : BaseWidget()

abstract class BaseWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
        RefreshWorker.schedule(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        update(context, manager, id)

    override fun onDeleted(context: Context, ids: IntArray) {
        val store = WeatherStore(context)
        ids.forEach(store::remove)
    }

    override fun onDisabled(context: Context) {
        // The other sizes may still be in use
        if (ids(context).isEmpty()) RefreshWorker.cancel(context)
    }

    companion object {
        private const val GOOGLE_APP = "com.google.android.googlequicksearchbox"

        fun ids(context: Context): List<Int> {
            val manager = AppWidgetManager.getInstance(context)
            return Catalog.providers.flatMap { manager.getAppWidgetIds(ComponentName(context, it)).toList() }
        }

        fun design(manager: AppWidgetManager, id: Int): Design =
            Catalog.design(manager.getAppWidgetInfo(id)?.provider?.className)

        fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val design = design(manager, id)
            val o = manager.getAppWidgetOptions(id)
            val density = context.resources.displayMetrics.density
            // Portrait size: narrowest width, tallest height
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 340
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 }
                ?: if (design == Design.SEARCH) 100 else 204
            val store = WeatherStore(context)
            val views = build(
                context, design, id, (w * density).toInt(), (h * density).toInt(),
                store.settings(id, design), store.weather(id), battery(context),
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
            )
            manager.updateAppWidget(id, views)
        }

        fun build(
            context: Context, design: Design, id: Int, width: Int, height: Int,
            settings: WidgetSettings, weather: Weather?, battery: Int, hour: Int,
        ): RemoteViews {
            // Launchers refuse bitmaps much larger than the screen
            val screen = context.resources.displayMetrics
            val limit = maxOf(screen.widthPixels, screen.heightPixels).toFloat()
            val shrink = min(1f, min(limit / width, limit / height))
            val result = WeatherRenderer(context).render(
                design, (width * shrink).toInt(), (height * shrink).toInt(), settings, weather, battery, hour)
            val line = result.dateLine
            val size = line.textSize / shrink
            val ascent = Paint().apply {
                typeface = line.typeface
                textSize = size
            }.fontMetrics.ascent

            val layout = if (design == Design.SEARCH) R.layout.widget_search else R.layout.widget_weather
            return RemoteViews(context.packageName, layout).apply {
                setImageViewBitmap(R.id.canvas, result.bitmap)
                setContentDescription(R.id.canvas, describe(design, settings, weather, battery))
                setViewPadding(
                    R.id.date_line, (line.left / shrink).toInt(),
                    (line.baseline / shrink + ascent).toInt(),
                    (width - line.right / shrink).toInt(), 0)
                setTextViewTextSize(R.id.clock, TypedValue.COMPLEX_UNIT_PX, size)

                val edit = PendingIntent.getActivity(
                    context, id,
                    Intent(context, WeatherConfigActivity::class.java)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        .setData(Uri.parse("widget://weather/$id")),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                if (design == Design.SEARCH) {
                    setOnClickPendingIntent(R.id.zone_search, google(context))
                    setOnClickPendingIntent(R.id.zone_edit, edit)
                } else {
                    setOnClickPendingIntent(R.id.root, edit)
                    setTextViewTextSize(R.id.condition, TypedValue.COMPLEX_UNIT_PX, size)
                    setTextViewText(R.id.condition, when {
                        weather != null -> " , " + WeatherText.condition(weather.code)
                        settings.city.isEmpty() -> " , Tap to set city"
                        else -> ""
                    })
                }
            }
        }

        /** The Google app, or its website on phones without it. */
        private fun google(context: Context): PendingIntent {
            val intent = context.packageManager.getLaunchIntentForPackage(GOOGLE_APP)
                ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
            return PendingIntent.getActivity(context, 0, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private fun describe(design: Design, s: WidgetSettings, w: Weather?, battery: Int) = buildString {
            append(s.title)
            if (w != null) {
                append(", ${WeatherText.temperature(w, s.fahrenheit)} degrees")
                append(", ${WeatherText.condition(w.code)}")
                if (design == Design.WEATHER) {
                    append(", humidity ${w.humidity}%")
                    append(", wind ${WeatherText.wind(w, s.fahrenheit)}")
                    append(", air ${WeatherText.air(w.aqi)}")
                }
            }
            if (design == Design.WEATHER) append(", battery $battery%")
        }

        private fun battery(context: Context) = context.getSystemService(BatteryManager::class.java)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    }
}
