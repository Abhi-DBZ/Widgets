package com.abhidbz.widgets

import android.app.Activity
import android.graphics.Bitmap
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import java.util.concurrent.Executors

/** The app's own look: a few building blocks used by all screens. */
class Ui(private val a: Activity) {
    fun dp(v: Int) = (v * a.resources.displayMetrics.density).toInt()

    fun column(pad: Int = 0) = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
    }

    fun page(fill: LinearLayout.() -> Unit) = ScrollView(a).apply {
        isVerticalScrollBarEnabled = false
        addView(column(20).apply(fill))
    }

    fun text(s: CharSequence, size: Float = 15f, color: Int = R.color.text, weight: Int = 400) = TextView(a).apply {
        text = s
        textSize = size
        setTextColor(a.getColor(color))
        typeface = Fonts.get(a, "outfit", weight)
    }

    fun LinearLayout.put(v: View, top: Int = 0, width: Int = MATCH_PARENT, height: Int = WRAP_CONTENT): View {
        addView(v, LinearLayout.LayoutParams(width, height).apply { topMargin = dp(top) })
        return v
    }

    fun LinearLayout.header(title: Int, subtitle: Int) {
        put(text(a.getString(title), 34f, weight = 600), 8)
        put(text(a.getString(subtitle), 16f, R.color.text_dim), 2)
    }

    fun LinearLayout.section(title: Int) = put(text(a.getString(title), 14f, R.color.accent, 600), 26)

    fun card(pad: Int = 16, fill: LinearLayout.() -> Unit) = column(pad).apply {
        setBackgroundResource(R.drawable.card)
        fill()
    }

    fun button(label: Int, click: () -> Unit) = text(a.getString(label), 16f, R.color.on_accent, 600).apply {
        gravity = Gravity.CENTER
        minHeight = dp(52)
        setBackgroundResource(R.drawable.button)
        setOnClickListener { click() }
    }

    /** One choice out of several, in a row that scrolls if it has to. */
    fun <T> chips(items: List<T>, selected: T, label: (T) -> String, pick: (T) -> Unit): View {
        val row = LinearLayout(a)
        for (item in items) row.addView(text(label(item), 15f, weight = 500).apply {
            gravity = Gravity.CENTER
            minHeight = dp(44)
            minWidth = dp(56)
            setPadding(dp(18), 0, dp(18), 0)
            setTextColor(a.getColorStateList(R.color.chip_text))
            setBackgroundResource(R.drawable.chip)
            isSelected = item == selected
            setOnClickListener {
                for (i in 0 until row.childCount) row.getChildAt(i).isSelected = row.getChildAt(i) === this
                pick(item)
            }
        }, LinearLayout.LayoutParams(WRAP_CONTENT, dp(44)).apply { marginEnd = dp(8) })
        return HorizontalScrollView(a).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        }
    }

    fun row(title: String, subtitle: String, subtitleColor: Int = R.color.text_dim, end: View? = null, click: (() -> Unit)? = null): View {
        val words = column().apply {
            addView(text(title, 16f, weight = 500))
            addView(text(subtitle, 14f, subtitleColor))
        }
        return LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(64)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            addView(words, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            if (end != null) addView(end)
            if (click != null) {
                setBackgroundResource(R.drawable.row)
                setOnClickListener { click() }
            }
        }
    }

    fun switchRow(title: Int, subtitle: Int, on: Boolean, change: (Boolean) -> Unit): View {
        val toggle = Switch(a).apply {
            isChecked = on
            contentDescription = a.getString(title)
            setOnCheckedChangeListener { _, v -> change(v) }
        }
        return row(a.getString(title), a.getString(subtitle), end = toggle) { toggle.toggle() }
    }

    fun field(value: String, hint: Int, type: Int) = EditText(a).apply {
        setText(value)
        setHint(hint)
        setSingleLine()
        inputType = type
        textSize = 17f
        typeface = Fonts.get(a, "outfit", 400)
        setTextColor(a.getColor(R.color.text))
        setHintTextColor(a.getColor(R.color.text_dim))
        setBackgroundResource(R.drawable.field)
        setPadding(dp(16), dp(14), dp(16), dp(14))
    }

    fun image() = ImageView(a).apply { adjustViewBounds = true }

    /** Draws off the main thread. Only the newest request for a view is shown. */
    fun draw(view: ImageView, make: () -> Bitmap) {
        val ticket = Any()
        view.tag = ticket
        drawing.execute {
            if (view.tag !== ticket) return@execute
            val bitmap = make()
            view.post { if (view.tag === ticket) view.setImageBitmap(bitmap) }
        }
    }

    companion object {
        val drawing = Executors.newSingleThreadExecutor()!!
    }
}
