package com.abhidbz.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Bundle
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Shows every widget in [Catalog]: pick a grid size, see it, add it. */
class MainActivity : Activity() {
    private val dp by lazy { resources.displayMetrics.density }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * dp).toInt()
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        list.addView(heading(R.string.app_name, 30f, 0))
        for (category in Catalog.categories) {
            list.addView(heading(category.name, 22f, 16))
            category.widgets.forEach { addWidget(list, it) }
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(list)
        })
    }

    private fun heading(text: Int, size: Float, top: Int) = TextView(this).apply {
        setText(text)
        textSize = size
        setTextColor(getColor(R.color.text))
        typeface = resources.getFont(R.font.montserrat_semibold)
        setPadding(0, (top * dp).toInt(), 0, 0)
    }

    private fun addWidget(list: LinearLayout, entry: WidgetEntry) {
        val name = getString(entry.design.label)
        val preview = ImageView(this).apply { adjustViewBounds = true }
        val add = Button(this).apply {
            isAllCaps = false
            textSize = 16f
            setTextColor(getColor(R.color.panel))
            setBackgroundResource(R.drawable.button)
        }
        val chips = RadioGroup(this).apply { orientation = LinearLayout.HORIZONTAL }

        fun select(size: WidgetSize) {
            val label = getString(R.string.grid_size, size.columns, size.rows)
            val width = resources.displayMetrics.widthPixels - 2 * (20 * dp).toInt()
            preview.setImageBitmap(SizePreview.draw(this, entry.design, size, width))
            preview.contentDescription = "$name, $label"
            add.text = getString(R.string.add_size, label)
            add.setOnClickListener { pin(size) }
        }

        entry.sizes.forEach { size ->
            chips.addView(RadioButton(this).apply {
                id = android.view.View.generateViewId()
                text = getString(R.string.grid_size, size.columns, size.rows)
                textSize = 15f
                buttonDrawable = null
                setBackgroundResource(R.drawable.chip)
                setTextColor(getColorStateList(R.color.chip_text))
                setPadding((18 * dp).toInt(), (10 * dp).toInt(), (18 * dp).toInt(), (10 * dp).toInt())
                setOnClickListener { select(size) }
            }, RadioGroup.LayoutParams(
                RadioGroup.LayoutParams.WRAP_CONTENT, (48 * dp).toInt(),
            ).apply { marginEnd = (8 * dp).toInt() })
        }
        (chips.getChildAt(0) as RadioButton).isChecked = true
        select(entry.sizes.first())

        list.addView(TextView(this).apply {
            text = name
            textSize = 16f
            setTextColor(getColor(R.color.text_dim))
        }, row(16))
        list.addView(preview, row(10))
        list.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(chips)
        }, row(12))
        list.addView(add, row(12))
    }

    private fun row(top: Int) = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = (top * dp).toInt() }

    private fun pin(size: WidgetSize) {
        val manager = AppWidgetManager.getInstance(this)
        val asked = manager.isRequestPinAppWidgetSupported &&
            manager.requestPinAppWidget(ComponentName(this, size.provider), null, null)
        if (!asked) Toast.makeText(this, R.string.add_unsupported, Toast.LENGTH_LONG).show()
    }
}
