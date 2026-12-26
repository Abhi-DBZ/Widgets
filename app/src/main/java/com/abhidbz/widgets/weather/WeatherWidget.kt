package com.abhidbz.widgets.weather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import com.abhidbz.widgets.R
import java.util.Calendar
import kotlin.math.min

class WeatherWidget : AppWidgetProvider() {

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

    override fun onDisabled(context: Context) = RefreshWorker.cancel(context)

    companion object {
        fun ids(context: Context): IntArray = AppWidgetManager.getInstance(context)
            .getAppWidgetIds(ComponentName(context, WeatherWidget::class.java))

        fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val o = manager.getAppWidgetOptions(id)
            val density = context.resources.displayMetrics.density
            // Portrait size: narrowest width, tallest height
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 340
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 204
            val store = WeatherStore(context)
            val views = build(
                context, id, (w * density).toInt(), (h * density).toInt(),
                store.settings(id), store.weather(id), battery(context),
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
            )
            manager.updateAppWidget(id, views)
        }

        fun build(
            context: Context, id: Int, width: Int, height: Int,
            settings: WidgetSettings, weather: Weather?, battery: Int, hour: Int,
        ): RemoteViews {
            // Launchers refuse bitmaps much larger than the screen
            val screen = context.resources.displayMetrics
            val limit = maxOf(screen.widthPixels, screen.heightPixels).toFloat()
            val shrink = min(1f, min(limit / width, limit / height))
            val result = WeatherRenderer(context).render(
                (width * shrink).toInt(), (height * shrink).toInt(), settings, weather, battery, hour)
            val date = result.dateLine
            val size = date.textSize / shrink
            val ascent = Paint().apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                textSize = size
            }.fontMetrics.ascent

            return RemoteViews(context.packageName, R.layout.widget_weather).apply {
                setImageViewBitmap(R.id.canvas, result.bitmap)
                setContentDescription(R.id.canvas, describe(settings, weather, battery))
                setViewPadding(
                    R.id.date_line, (date.left / shrink).toInt(),
                    (date.baseline / shrink + ascent).toInt(),
                    (width - date.right / shrink).toInt(), 0)
                setTextViewTextSize(R.id.clock, TypedValue.COMPLEX_UNIT_PX, size)
                setTextViewTextSize(R.id.condition, TypedValue.COMPLEX_UNIT_PX, size)
                setTextViewText(R.id.condition, when {
                    weather != null -> " , " + WeatherText.condition(weather.code)
                    settings.city.isEmpty() -> " , Tap to set city"
                    else -> ""
                })
                val edit = Intent(context, WeatherConfigActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .setData(Uri.parse("widget://weather/$id"))
                setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(
                    context, id, edit, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            }
        }

        private fun describe(s: WidgetSettings, w: Weather?, battery: Int) = buildString {
            append(s.title)
            if (w != null) {
                append(", ${WeatherText.temperature(w, s.fahrenheit)} degrees")
                append(", humidity ${w.humidity}%")
                append(", wind ${WeatherText.wind(w, s.fahrenheit)}")
                append(", air ${WeatherText.air(w.aqi)}")
            }
            append(", battery $battery%")
        }

        private fun battery(context: Context) = context.getSystemService(BatteryManager::class.java)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    }
}
