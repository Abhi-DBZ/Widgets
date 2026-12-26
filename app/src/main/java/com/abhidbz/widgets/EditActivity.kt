package com.abhidbz.widgets

import android.app.Activity
import android.app.DatePickerDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Design, text and background of one placed widget. The launcher opens it too, when it adds one. */
class EditActivity : Activity() {
    private val ui = Ui(this)
    private var id = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var slot: Slot
    private lateinit var options: WidgetOptions
    private val preview by lazy { ui.image() }
    private val form by lazy { ui.column() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        setResult(RESULT_CANCELED, result())
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        slot = Updater.slot(AppWidgetManager.getInstance(this), id)
        options = savedInstanceState?.getString("options")?.let(Store::parse) ?: Updater.options(this, id)

        with(ui) {
            setContentView(page {
                put(text(getString(R.string.edit_title), 30f, weight = 600), 8)
                put(preview, 16)
                put(form)
                put(button(R.string.save) { save() }, 28)
            }.apply { fitsSystemWindows = true })
        }
        build()
    }

    override fun onSaveInstanceState(state: Bundle) {
        super.onSaveInstanceState(state)
        if (::options.isInitialized) state.putString("options", Store.write(options))
    }

    private fun build(): Unit = with(ui) {
        form.removeAllViews()
        val spec = options.spec
        val choices = Catalog.specs(slot)
        form.section(R.string.label_style)
        form.put(chips(choices.map { it.style }.distinct(), spec.style, { getString(it.label) }) { style ->
            // Keep the design if this style has it too
            change(choices.firstOrNull { it.style == style && it.kind == spec.kind } ?: choices.first { it.style == style })
        }, 8)
        form.section(R.string.label_design)
        form.put(chips(choices.filter { it.style == spec.style }, spec, { getString(it.kind.label) }) { change(it) }, 8)

        if (spec.hasTitle) {
            form.section(R.string.label_text)
            val field = field(options.title, R.string.hint_text,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
            field.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(s: Editable) {
                    options = options.copy(title = s.toString().trim())
                    redraw()
                }
            })
            form.put(field, 8)
        }
        if (spec.kind == Kind.COUNTDOWN) {
            form.put(card(4) { addView(dateRow()) }, 12)
        }
        if (spec.style == Style.MINIMAL) {
            form.put(card(4) {
                addView(switchRow(R.string.dark_background, R.string.dark_background_text, options.dark) {
                    options = options.copy(dark = it)
                    redraw()
                })
            }, 12)
        }
        redraw()
    }

    private fun dateRow(): View = ui.row(getString(R.string.label_date),
        options.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))) {
        val d = options.date
        DatePickerDialog(this, { _, year, month, day ->
            options = options.copy(date = LocalDate.of(year, month + 1, day))
            build()
        }, d.year, d.monthValue - 1, d.dayOfMonth).show()
    }

    private fun change(spec: Spec) {
        val title = if (spec.kind == options.spec.kind && spec.hasTitle && options.title.isNotEmpty()) options.title
        else spec.kind.defaultTitle.orEmpty()
        options = options.copy(spec = spec, title = title)
        build()
    }

    private fun redraw() {
        val o = options
        val width = resources.displayMetrics.widthPixels - 2 * ui.dp(20)
        ui.draw(preview) { SizePreview.draw(this, slot, o, width) }
    }

    private fun save() {
        Store(this).apply {
            saveOptions(id, options)
            clearPending(slot)
        }
        Updater.update(this, AppWidgetManager.getInstance(this), id)
        RefreshWorker.schedule(this)
        RefreshWorker.runNow(this)
        setResult(RESULT_OK, result())
        finish()
    }

    private fun result() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
}
