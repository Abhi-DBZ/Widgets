package com.abhidbz.widgets.weather

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import com.abhidbz.widgets.R
import kotlin.concurrent.thread

/** Opens when the widget is added and whenever it is tapped. */
class WeatherConfigActivity : Activity() {
    private var id = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var titleField: EditText
    private lateinit var city: EditText
    private lateinit var fahrenheit: Switch
    private lateinit var dark: Switch
    private lateinit var save: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, result())
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()

        val s = WeatherStore(this).settings(id, BaseWidget.design(AppWidgetManager.getInstance(this), id))
        val pad = (20 * resources.displayMetrics.density).toInt()
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        fun label(text: Int, size: Float = 14f) = form.addView(TextView(this).apply {
            setText(text)
            textSize = size
            setPadding(0, pad, 0, 0)
        })
        fun field(viewId: Int, value: String, hint: Int) = EditText(this).apply {
            this.id = viewId
            setText(value)
            setHint(hint)
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            form.addView(this)
        }
        fun switch(viewId: Int, text: Int, on: Boolean) = Switch(this).apply {
            this.id = viewId
            setText(text)
            isChecked = on
            setPadding(0, pad, 0, 0)
            form.addView(this)
        }
        label(R.string.config_title, 24f)
        label(R.string.label_title)
        titleField = field(1, s.title, R.string.hint_title)
        label(R.string.label_city)
        city = field(2, s.city, R.string.hint_city)
        fahrenheit = switch(3, R.string.use_fahrenheit, s.fahrenheit)
        dark = switch(4, R.string.dark_background, s.darkBackground)
        save = Button(this).apply {
            setText(R.string.save)
            setOnClickListener { save(s) }
        }
        form.addView(save, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = pad })
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(form)
        })
    }

    private fun save(old: WidgetSettings) {
        val name = city.text.toString().trim()
        val new = old.copy(
            title = titleField.text.toString().trim(),
            fahrenheit = fahrenheit.isChecked,
            darkBackground = dark.isChecked,
        )
        if (name == old.city) return finishWith(new)
        if (name.isEmpty()) return finishWith(new.copy(city = "", latitude = 0.0, longitude = 0.0))

        save.isEnabled = false
        save.setText(R.string.saving)
        thread {
            val found = runCatching { WeatherApi.findCity(name) }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                val hit = found.getOrNull()
                if (hit != null) {
                    finishWith(new.copy(city = hit.name, latitude = hit.latitude, longitude = hit.longitude))
                } else {
                    save.isEnabled = true
                    save.setText(R.string.save)
                    city.error = getString(if (found.isFailure) R.string.city_failed else R.string.city_not_found)
                    city.requestFocus()
                }
            }
        }
    }

    private fun finishWith(s: WidgetSettings) {
        WeatherStore(this).saveSettings(id, s)
        BaseWidget.update(this, AppWidgetManager.getInstance(this), id)
        RefreshWorker.schedule(this)
        RefreshWorker.runNow(this)
        setResult(RESULT_OK, result())
        finish()
    }

    private fun result() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
}
