package com.abhidbz.widgets

import android.Manifest
import android.app.Activity
import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.AnalogClock
import android.widget.FrameLayout
import android.widget.TextView
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** Uses the real drawing code and layouts. Pictures go to build/screenshots, which CI uploads. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetsTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val sample = SizePreview.sample

    @Before fun clock() {
        // Workers never run here: the tests check what they start, not the network
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().setExecutor { }.build())
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        SystemClock.setCurrentTimeMillis((19 * 60 + 23) * 60_000L) // a Thursday, 19:23
    }

    private fun save(name: String, image: Bitmap) {
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** What a launcher does: inflate the widget, attach it to a window, lay it out. */
    private fun place(o: WidgetOptions, width: Int, height: Int, shared: Shared = sample, name: String? = null): View {
        val parent = FrameLayout(context)
        val view = Updater.build(context, 1, width, height, o, shared).apply(context, parent)
        parent.addView(view)
        Robolectric.buildActivity(Activity::class.java).setup().get().setContentView(parent)
        shadowOf(Looper.getMainLooper()).idle()
        parent.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, width, height)
        if (name != null) {
            val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            Canvas(out).apply { drawColor(Color.rgb(60, 70, 90)) }.also(parent::draw)
            save(name, out)
        }
        return view
    }

    @Test fun everyDesignWorksAsWidget() {
        for (style in Style.entries) for (kind in Catalog.kinds(style)) {
            val slot = kind.slots.first()
            val v = place(SizePreview.options(Spec(kind, style)), slot.columns * 240, slot.rows * 280,
                name = "live_${style}_$kind".lowercase())
            assertTrue("$style $kind", v.findViewById<View>(R.id.root).hasOnClickListeners())
            if (kind == Kind.ANALOG) assertTrue((v as ViewGroup).getChildAt(1) is AnalogClock)
            if (kind == Kind.DIGITAL && style == Style.MINIMAL) {
                assertEquals("19", v.findViewById<TextView>(R.id.clock1).text.toString())
                assertEquals("23", v.findViewById<TextView>(R.id.clock2).text.toString())
            }
            if (kind == Kind.WEATHER && style == Style.MINIMAL) {
                assertEquals("Thu, 19.23 , Scattered Clouds", v.findViewById<TextView>(R.id.clock1).text.toString())
            }
        }
    }

    @Test fun sheets() {
        for (style in Style.entries) {
            val kinds = Catalog.kinds(style)
            val wide = kinds.filter { it.slots.first().columns > 2 }
            val small = kinds - wide.toSet()
            val out = Bitmap.createBitmap(1080, 60 + wide.size * 560 + (small.size + 1) / 2 * 520, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            val paint = android.graphics.Paint()
            paint.shader = android.graphics.LinearGradient(0f, 0f, 1080f, out.height.toFloat(),
                SizePreview.wallpaper(style), null, android.graphics.Shader.TileMode.CLAMP)
            c.drawPaint(paint)
            var y = 40f
            for (kind in wide) {
                SizePreview.widget(context, c, RectF(40f, y, 1040f, y + 520), SizePreview.options(Spec(kind, style)), sample)
                y += 560
            }
            small.forEachIndexed { i, kind ->
                val x = 40f + i % 2 * 510
                SizePreview.widget(context, c, RectF(x, y, x + 490, y + 490), SizePreview.options(Spec(kind, style)), sample)
                if (i % 2 == 1) y += 520
            }
            save("sheet_${style.name.lowercase()}", out)
        }
        for ((name, spec) in listOf("weather" to Spec(Kind.WEATHER, Style.MINIMAL), "search" to Spec(Kind.SEARCH, Style.MINIMAL),
            "digital" to Spec(Kind.DIGITAL, Style.MINIMAL))) {
            val out = Bitmap.createBitmap(if (name == "digital") 540 else 1080, if (name == "search") 324 else if (name == "weather") 640 else 540,
                Bitmap.Config.ARGB_8888)
            SizePreview.widget(context, Canvas(out), RectF(0f, 0f, out.width.toFloat(), out.height.toFloat()),
                SizePreview.options(spec).copy(dark = true), sample)
            save("preview_$name", out)
        }
    }

    @Test fun oddValues() {
        val hot = Weather(43.0, 100, 120.0, 95, false, 320, 45.0, -12.0, sample.weather!!.hours.map { Hour(it.hour, -21.0, 71) }, 0)
        val odd = Shared("Thiruvananthapuram city", true, false, hot, 3, false, List(7) { 123_456 }, 10_000, LocalDate.of(2026, 8, 31), 2)
        val empty = Shared("", true, true, null, 100, true, null, 10_000, LocalDate.of(2026, 2, 1), 9)
        for ((name, shared) in listOf("odd" to odd, "empty" to empty)) {
            val out = Bitmap.createBitmap(4 * 540, 8 * 420, Bitmap.Config.ARGB_8888)
            val c = Canvas(out).apply { drawColor(Color.rgb(70, 74, 110)) }
            Style.entries.forEachIndexed { x, style ->
                Catalog.kinds(style).forEach { kind ->
                    val o = SizePreview.options(Spec(kind, style)).copy(title = "A very long title that I typed", date = LocalDate.of(2031, 1, 1))
                    val l = x * 540f + 20
                    val t = kind.ordinal * 420f + 10
                    SizePreview.widget(context, c, RectF(l, t, l + if (kind.ordinal < 2) 500 else 400, t + if (kind.ordinal < 2) 300 else 400), o, shared)
                }
            }
            save("values_$name", out)
        }
    }

    /** The launcher places a widget by its info file, so that must agree with the size in the app. */
    @Test fun everySizeIsDeclaredCorrectly() {
        val ns = "http://schemas.android.com/apk/res/android"
        for (slot in Slot.entries) {
            val receiver = context.packageManager.getReceiverInfo(
                ComponentName(context, slot.provider), PackageManager.GET_META_DATA)
            val xml = context.resources.getXml(receiver.metaData.getInt("android.appwidget.provider"))
            while (xml.next() != XmlPullParser.START_TAG) Unit
            assertEquals(slot.columns, xml.getAttributeIntValue(ns, "targetCellWidth", 0))
            assertEquals(slot.rows, xml.getAttributeIntValue(ns, "targetCellHeight", 0))
            assertEquals(slot, Slot.of(slot.provider.name))
            val spec = Catalog.default(slot)
            save("size_${slot.name.lowercase()}", SizePreview.draw(context, slot, SizePreview.options(spec), 720))
        }
    }

    @Test fun addingFromTheAppKeepsTheDesign() {
        val manager = AppWidgetManager.getInstance(context)
        val wanted = WidgetOptions(Spec(Kind.STEPS, Style.GLASS))
        val id = shadowOf(manager).createWidget(Widget2x2::class.java, R.layout.widget_plain)
        context.sendBroadcast(Intent()) // nothing pending: the default design
        assertEquals(Catalog.default(Slot.S2X2), Updater.options(context, id).spec)
        PinnedReceiver().onReceive(context, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra("options", Store.write(wanted)))
        assertEquals(wanted, Updater.options(context, id))

        val store = Store(context)
        store.setPending(Slot.S3X3, wanted)
        assertEquals(wanted, store.pending(Slot.S3X3))
        assertNull(store.pending(Slot.S2X2))
        store.clearPending(Slot.S3X3)
        assertNull(store.pending(Slot.S3X3))
    }

    @Test fun tapsOpenOtherApps() {
        // Not set up yet: open the setup
        assertEquals(MainActivity::class.java.name, Taps.intent(context, TapTarget.WEATHER).component?.className)
        Store(context).setPlace("Lucknow", 26.8, 80.9)
        assertEquals("www.google.com", Taps.intent(context, TapTarget.WEATHER).data?.host)
        val pm = shadowOf(context.packageManager)
        val weather = ComponentName("com.miui.weather2", "com.miui.weather2.Main")
        pm.addActivityIfNotPresent(weather)
        pm.addIntentFilterForActivity(weather, android.content.IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
        assertEquals("com.miui.weather2", Taps.intent(context, TapTarget.WEATHER).component?.packageName)
        Store(context).setTapApp(TapTarget.CLOCK, "com.miui.weather2")
        assertEquals("com.miui.weather2", Taps.intent(context, TapTarget.CLOCK).component?.packageName)
    }

    @Test fun stepsPerDay() {
        val h = 3_600_000L
        var log = StepLog().add(5000, 10 * h, ZoneOffset.UTC)
        assertEquals(0, log.week(LocalDate.ofEpochDay(0)).last()) // steps before the first reading don't count
        log = log.add(5600, 12 * h, ZoneOffset.UTC)
        assertEquals(600, log.week(LocalDate.ofEpochDay(0)).last())
        log = log.add(200, 22 * h, ZoneOffset.UTC) // the phone was restarted
        assertEquals(800, log.week(LocalDate.ofEpochDay(0)).last())
        log = log.add(600, 26 * h, ZoneOffset.UTC) // half of it before midnight
        assertEquals(listOf(1000, 200), log.week(LocalDate.ofEpochDay(1)).takeLast(2))
        val store = Store(context)
        store.stepLog = log
        assertEquals(log, store.stepLog)
    }

    @Test fun readsForecast() {
        val w = WeatherApi.parse(JSONObject("""{"current":{"temperature_2m":21.1,"relative_humidity_2m":84,
            "wind_speed_10m":14.5,"weather_code":2,"is_day":0},"hourly":{"time":["2026-12-26T19:00","2026-12-26T20:00"],
            "temperature_2m":[21.0,20.0],"weather_code":[2,61]},"daily":{"temperature_2m_max":[24.4],"temperature_2m_min":[11.6]}}"""), 75, 5)
        val store = Store(context)
        store.weather = w
        val back = store.weather!!
        assertEquals(listOf(19, 20), back.hours.map { it.hour })
        assertEquals("70", WeatherText.degrees(back.celsius, true))
        assertEquals("9mph", WeatherText.wind(back.windKmh, true))
        assertEquals(75, back.aqi)
        store.setPlace("Delhi", 28.6, 77.2)
        assertNull(store.weather)
    }

    private fun shotOf(view: View, name: String, width: Int = 1233) {
        repeat(3) {
            Ui.drawing.submit {}.get(60, TimeUnit.SECONDS)
            shadowOf(Looper.getMainLooper()).idle()
        }
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val out = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        Canvas(out).apply { drawColor(Color.rgb(17, 17, 20)) }.also(view::draw)
        save(name, Bitmap.createScaledBitmap(out, width / 2, view.height / 2, true))
    }

    @Test fun appScreens() {
        shadowOf(context as Application).grantPermissions(Manifest.permission.ACTIVITY_RECOGNITION)
        Store(context).setPlace("Lucknow", 26.8, 80.9)
        for ((tab, name) in listOf(MainActivity.TAB_WIDGETS to "app_widgets", MainActivity.TAB_SETUP to "app_setup")) {
            val a = Robolectric.buildActivity(MainActivity::class.java,
                Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, tab)).setup().get()
            val root = (a.findViewById<ViewGroup>(android.R.id.content)).getChildAt(0) as ViewGroup
            shotOf(((root.getChildAt(0) as ViewGroup).getChildAt(0) as ViewGroup).getChildAt(0), name)
            shotOf(root.getChildAt(1), "app_tabs")
        }
        val id = shadowOf(AppWidgetManager.getInstance(context)).createWidget(Widget2x2::class.java, R.layout.widget_plain)
        val edit = Robolectric.buildActivity(EditActivity::class.java,
            Intent(context, EditActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)).setup().get()
        shotOf((edit.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup).getChildAt(0), "app_edit")
    }
}
