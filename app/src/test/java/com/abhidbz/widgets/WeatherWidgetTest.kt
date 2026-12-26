package com.abhidbz.widgets

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.abhidbz.widgets.weather.*
import org.junit.Assert.*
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
import java.util.TimeZone

/** Draws the real widget layout to build/screenshots, which CI uploads. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeatherWidgetTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val sample = Weather(21.1, 84, 14.5, 2, false, 75, 0)

    private fun shot(name: String, s: WidgetSettings, w: Weather?, width: Int = 1080, height: Int = 640,
                     battery: Int = 61, hour: Int = 19, design: Design = Design.WEATHER): View {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        SystemClock.setCurrentTimeMillis((19 * 60 + 23) * 60_000L) // a Thursday, 19:23
        val parent = FrameLayout(context)
        val view = BaseWidget.build(context, design, 1, width, height, s, w, battery, hour).apply(context, parent)
        parent.addView(view)
        // TextClock only starts once it is in a visible window
        Robolectric.buildActivity(Activity::class.java).setup().get().setContentView(parent)
        shadowOf(Looper.getMainLooper()).idle()
        parent.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, width, height)
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(out).apply { if (!s.darkBackground) drawColor(Color.rgb(60, 70, 90)) }.also(parent::draw)
        save(name, out)
        return view
    }

    private fun save(name: String, image: Bitmap) {
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun searchWidget() {
        val v = shot("search_preview", WidgetSettings("GOOGLE", "X", darkBackground = true), sample,
            height = 324, design = Design.SEARCH)
        assertEquals("19:23", v.findViewById<TextView>(R.id.clock).text.toString())
        assertTrue(v.findViewById<View>(R.id.zone_search).hasOnClickListeners())
        assertTrue(v.findViewById<View>(R.id.zone_edit).hasOnClickListeners())
        shot("search_no_city", WidgetSettings("GOOGLE"), null, height = 300, design = Design.SEARCH)
        shot("search_long", WidgetSettings("A long label of my own", "X", fahrenheit = false),
            sample.copy(code = 82, celsius = -12.0), height = 560, design = Design.SEARCH)
    }

    /** The launcher places a widget by its info file, so that must agree with the size on the button. */
    @Test fun everySizeIsDeclaredCorrectly() {
        val ns = "http://schemas.android.com/apk/res/android"
        for (entry in Catalog.entries) for (size in entry.sizes) {
            val receiver = context.packageManager.getReceiverInfo(
                ComponentName(context, size.provider), PackageManager.GET_META_DATA)
            val xml = context.resources.getXml(receiver.metaData.getInt("android.appwidget.provider"))
            while (xml.next() != XmlPullParser.START_TAG) Unit
            assertEquals(size.provider.name, size.columns, xml.getAttributeIntValue(ns, "targetCellWidth", 0))
            assertEquals(size.provider.name, size.rows, xml.getAttributeIntValue(ns, "targetCellHeight", 0))
            assertEquals(entry.design, Catalog.design(size.provider.name))
            save("size_${entry.design.name.lowercase()}_${size.columns}x${size.rows}",
                SizePreview.draw(context, entry.design, size, 1080))
        }
    }

    @Test fun appScreen() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val list = (activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup).getChildAt(0)
        list.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        list.layout(0, 0, list.measuredWidth, list.measuredHeight)
        val out = Bitmap.createBitmap(list.width, list.height, Bitmap.Config.ARGB_8888)
        Canvas(out).apply { drawColor(Color.rgb(22, 22, 22)) }.also(list::draw)
        save("app_screen", out)
    }

    @Test fun matchesDesign() {
        val v = shot("preview", WidgetSettings(city = "X", darkBackground = true), sample)
        assertEquals("Thu, 19.23", v.findViewById<TextView>(R.id.clock).text.toString())
        assertEquals(" , Scattered Clouds", v.findViewById<TextView>(R.id.condition).text.toString())
    }

    @Test fun otherStates() {
        shot("transparent_wide", WidgetSettings("My own title", "X", fahrenheit = false),
            sample.copy(code = 63, celsius = 38.0, aqi = 180), height = 480, battery = 100, hour = 13)
        shot("long_title", WidgetSettings("A very long title that somebody typed in here", "X", darkBackground = true),
            sample.copy(code = 0, celsius = 40.0, isDay = true), battery = 3, hour = 8)
        shot("no_city", WidgetSettings(), null, width = 700, height = 700)
        shot("storm_small", WidgetSettings("तूफ़ान", "X", darkBackground = true),
            sample.copy(code = 95, celsius = -12.0), width = 540, height = 330)
    }

    @Test fun titleIsSavedPerWidget() {
        val store = WeatherStore(context)
        store.saveSettings(7, WidgetSettings("Mine", "Lucknow", 26.8, 80.9))
        store.saveWeather(7, sample)
        store.saveSettings(7, store.settings(7).copy(title = "Changed"))
        assertEquals("Changed", store.settings(7).title)
        assertEquals(sample, store.weather(7))
        assertEquals("Black Hole", store.settings(8).title)
        assertEquals("GOOGLE", store.settings(8, Design.SEARCH).title)
        store.saveSettings(7, store.settings(7).copy(city = "Delhi", latitude = 28.6))
        assertNull(store.weather(7))
    }

    @Test fun convertsUnits() {
        assertEquals("70", WeatherText.temperature(sample, true))
        assertEquals("21", WeatherText.temperature(sample, false))
        assertEquals("9mph", WeatherText.wind(sample, true))
    }
}
