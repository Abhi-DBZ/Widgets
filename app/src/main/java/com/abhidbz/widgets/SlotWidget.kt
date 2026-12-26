package com.abhidbz.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.min

class Widget2x2 : SlotWidget()
class Widget3x3 : SlotWidget()
class Widget4x1 : SlotWidget()
class Widget4x2 : SlotWidget()
class Widget4x3 : SlotWidget()
class Widget5x1 : SlotWidget()
class Widget5x2 : SlotWidget()
class Widget5x3 : SlotWidget()

/** A place on the home screen that can hold any design that comes in its size. */
abstract class SlotWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val store = Store(context)
        val slot = Slot.of(javaClass.name)
        for (id in ids) {
            val pending = store.pending(slot)
            if (store.options(id) == null && pending != null) {
                store.saveOptions(id, pending)
                store.clearPending(slot)
            }
            Updater.update(context, manager, id)
        }
        RefreshWorker.schedule(context)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        Updater.update(context, manager, id)

    override fun onDeleted(context: Context, ids: IntArray) {
        val store = Store(context)
        ids.forEach(store::remove)
    }

    override fun onDisabled(context: Context) {
        // Other sizes may still be in use
        if (Updater.ids(context).isEmpty()) RefreshWorker.cancel(context)
    }
}

/** The launcher reports here which widget it made for the "Add" button. */
class PinnedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val options = intent.getStringExtra(EXTRA_OPTIONS) ?: return
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val manager = AppWidgetManager.getInstance(context)
        val store = Store(context)
        store.saveOptions(id, Store.parse(options))
        store.clearPending(Updater.slot(manager, id))
        Updater.update(context, manager, id)
        RefreshWorker.runNow(context)
    }

    companion object {
        private const val EXTRA_OPTIONS = "options"

        /** Asks the launcher to place a widget. False if it can't do that. */
        fun request(context: Context, slot: Slot, options: WidgetOptions): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            Store(context).setPending(slot, options)
            // Mutable, because the launcher adds the new widget's id
            val done = PendingIntent.getBroadcast(context, slot.ordinal,
                Intent(context, PinnedReceiver::class.java).putExtra(EXTRA_OPTIONS, Store.write(options)),
                PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0))
            return manager.requestPinAppWidget(ComponentName(context, slot.provider), null, done)
        }
    }
}

object Updater {
    private val boxes = intArrayOf(R.id.box1, R.id.box2, R.id.box3)
    private val clocks = intArrayOf(R.id.clock1, R.id.clock2, R.id.clock3)

    fun ids(context: Context): List<Int> {
        val manager = AppWidgetManager.getInstance(context)
        return Slot.entries.flatMap { manager.getAppWidgetIds(ComponentName(context, it.provider)).toList() }
    }

    fun slot(manager: AppWidgetManager, id: Int) = Slot.of(manager.getAppWidgetInfo(id)?.provider?.className)

    fun options(context: Context, id: Int): WidgetOptions {
        val store = Store(context)
        val slot = slot(AppWidgetManager.getInstance(context), id)
        return store.options(id) ?: store.pending(slot) ?: WidgetOptions(Catalog.default(slot))
    }

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val shared = shared(context)
        ids(context).forEach { update(context, manager, it, shared) }
    }

    fun update(context: Context, manager: AppWidgetManager, id: Int, shared: Shared = shared(context)) {
        val slot = slot(manager, id)
        val o = manager.getAppWidgetOptions(id)
        val density = context.resources.displayMetrics.density
        // Portrait size: narrowest width, tallest height
        val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: (slot.columns * 85)
        val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: (slot.rows * 96)
        manager.updateAppWidget(id,
            build(context, id, (w * density).toInt(), (h * density).toInt(), options(context, id), shared))
    }

    fun shared(context: Context): Shared {
        val store = Store(context)
        val battery = context.getSystemService(BatteryManager::class.java)
        val today = LocalDate.now()
        return Shared(
            store.city, store.fahrenheit, store.clock24, store.weather,
            battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100), battery.isCharging,
            if (Steps.allowed(context)) store.stepLog.week(today) else null, store.stepGoal,
            today, LocalTime.now().hour,
        )
    }

    fun build(context: Context, id: Int, width: Int, height: Int, options: WidgetOptions, shared: Shared): RemoteViews {
        // Launchers refuse bitmaps much larger than the screen
        val screen = context.resources.displayMetrics
        val limit = maxOf(screen.widthPixels, screen.heightPixels).toFloat()
        val shrink = min(1f, min(limit / width, limit / height))
        val drawn = Painter(context).draw((width * shrink).toInt(), (height * shrink).toInt(), options, shared)
        val spec = options.spec

        return RemoteViews(context.packageName, layout(spec)).apply {
            setImageViewBitmap(R.id.canvas, drawn.bitmap)
            setContentDescription(R.id.canvas, describe(context, options, shared))
            drawn.live.forEachIndexed { i, t ->
                val size = t.size / shrink
                val top = t.baseline / shrink + t.paint(size).fontMetrics.ascent
                setViewPadding(boxes[i], (t.left / shrink).toInt(), top.toInt(), (width - t.right / shrink).toInt(), 0)
                setTextViewTextSize(clocks[i], TypedValue.COMPLEX_UNIT_PX, size)
                setTextColor(clocks[i], t.color)
                setCharSequence(clocks[i], "setFormat12Hour", t.pattern)
                setCharSequence(clocks[i], "setFormat24Hour", t.pattern)
            }
            setOnClickPendingIntent(R.id.root, tap(context, id, Taps.target(spec.kind)))
            if (spec.kind == Kind.SEARCH) {
                setOnClickPendingIntent(R.id.zone_left, tap(context, id, TapTarget.GOOGLE))
                setOnClickPendingIntent(R.id.zone_right, tap(context, id, TapTarget.WEATHER))
            }
        }
    }

    private fun tap(context: Context, id: Int, target: TapTarget) = PendingIntent.getActivity(
        context, id * 10 + target.ordinal, Taps.intent(context, target),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun layout(spec: Spec) = when (spec.kind) {
        Kind.SEARCH -> R.layout.widget_search
        Kind.WEATHER -> if (spec.style == Style.MINIMAL) R.layout.widget_weather_minimal else R.layout.widget_plain
        Kind.DIGITAL -> when (spec.style) {
            Style.MINIMAL -> R.layout.widget_digital_minimal
            Style.MATERIAL -> R.layout.widget_digital_material
            Style.IOS -> R.layout.widget_digital_ios
            Style.GLASS -> R.layout.widget_digital_glass
        }
        Kind.ANALOG -> when (spec.style) {
            Style.MINIMAL -> R.layout.widget_analog_minimal
            Style.MATERIAL -> R.layout.widget_analog_material
            Style.IOS -> R.layout.widget_analog_ios
            Style.GLASS -> R.layout.widget_analog_glass
        }
        else -> R.layout.widget_plain
    }

    private fun describe(context: Context, o: WidgetOptions, s: Shared): String {
        val name = context.getString(o.spec.kind.label)
        val w = s.weather
        return when (o.spec.kind) {
            Kind.WEATHER, Kind.SEARCH -> if (w == null) name else
                "$name, ${s.city}, ${WeatherText.degrees(w.celsius, s.fahrenheit)} degrees, ${WeatherText.condition(w.code)}"
            Kind.STEPS -> "$name, ${s.steps?.last() ?: 0}"
            Kind.BATTERY -> "$name, ${s.battery}%"
            Kind.COUNTDOWN -> "${o.title}, ${Painter.daysLeft(o, s)} days"
            else -> name
        }
    }
}
