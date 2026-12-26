package com.abhidbz.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.abhidbz.widgets.weather.WeatherWidget

/** Lists every widget in the app. To add a new one, append it to [catalog]. */
class MainActivity : Activity() {

    private class Entry(val name: Int, val preview: Int, val provider: Class<out AppWidgetProvider>)

    private val catalog = listOf(
        Entry(R.string.weather_widget_name, R.drawable.preview_weather, WeatherWidget::class.java),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        list.addView(TextView(this).apply {
            setText(R.string.app_name)
            textSize = 28f
            typeface = resources.getFont(R.font.montserrat_semibold)
        })
        for (entry in catalog) {
            list.addView(ImageView(this).apply {
                setImageResource(entry.preview)
                adjustViewBounds = true
                setPadding(0, pad, 0, pad / 2)
            })
            list.addView(TextView(this).apply {
                setText(entry.name)
                textSize = 16f
                gravity = Gravity.CENTER_HORIZONTAL
            })
            list.addView(Button(this).apply {
                setText(R.string.add_to_home)
                setOnClickListener { pin(entry) }
            })
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(list)
        })
    }

    private fun pin(entry: Entry) {
        val manager = AppWidgetManager.getInstance(this)
        val asked = manager.isRequestPinAppWidgetSupported &&
            manager.requestPinAppWidget(ComponentName(this, entry.provider), null, null)
        if (!asked) Toast.makeText(this, R.string.add_unsupported, Toast.LENGTH_LONG).show()
    }
}
