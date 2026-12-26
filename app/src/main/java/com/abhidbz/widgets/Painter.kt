package com.abhidbz.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws every widget as a bitmap, because launchers don't load an app's own fonts. Only the time
 * and date are separate: they are live TextClocks in the phone's font, placed as [Live] says.
 */
class Painter(private val context: Context) {

    /** A TextClock, in pixels. Its font must be the same as in the widget's layout file. */
    class Live(
        val left: Float, val baseline: Float, val right: Float, val size: Float, val color: Int,
        val pattern: String, private val family: String, private val bold: Boolean = false,
        val center: Boolean = false, val caps: Boolean = false, private val spacing: Float = 0f,
    ) {
        fun paint(size: Float = this.size) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(family, if (bold) Typeface.BOLD else Typeface.NORMAL)
            textSize = size
            letterSpacing = spacing
            color = this@Live.color
        }
    }

    class Drawn(val bitmap: Bitmap, val live: List<Live>)

    private lateinit var c: Canvas
    private lateinit var pen: Pen
    private lateinit var o: WidgetOptions
    private lateinit var s: Shared
    private var width = 0
    private var height = 0
    private val live = mutableListOf<Live>()

    fun draw(width: Int, height: Int, options: WidgetOptions, shared: Shared): Drawn {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        this.width = width
        this.height = height
        c = Canvas(bitmap)
        o = options
        s = shared
        live.clear()
        pen = Pen(context, c, when (o.spec.style) {
            Style.MINIMAL -> "montserrat"
            Style.MATERIAL, Style.GLASS -> "outfit"
            Style.IOS -> "inter"
        })
        when (o.spec.style) {
            Style.MINIMAL -> minimal()
            Style.MATERIAL -> material()
            Style.IOS -> ios()
            Style.GLASS -> glass()
        }
        return Drawn(bitmap, live.toList())
    }

    // ---- shared pieces ----

    private fun card(frame: Frame, radius: Float, color: Int, color2: Int = color) {
        val r = min(radius * frame.scale, min(width, height) / 2f)
        c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, height.toFloat(), color, color2, Shader.TileMode.CLAMP)
        })
    }

    private fun square(margin: Float = 0f) = Frame(width, height, BOX, BOX, margin)

    private fun Frame.live(
        x: Float, y: Float, size: Float, color: Int, pattern: String, family: String, bold: Boolean = false,
        center: Boolean = false, caps: Boolean = false, spacing: Float = 0f, right: Float = w,
    ) {
        live += Live(this.x + x * scale, this.y + y * scale, this.x + right * scale, size * scale,
            color, pattern, family, bold, center, caps, spacing)
    }

    private fun hours() = if (s.clock24) "HH" else "hh"
    private fun time() = if (s.clock24) "HH:mm" else "h:mm"
    private fun temp(celsius: Double) = WeatherText.degrees(celsius, s.fahrenheit) + "°"
    private fun waiting() = if (s.city.isEmpty()) "Tap to set city" else "Waiting for weather"
    private fun stepsToday() = s.steps?.let { "%,d".format(it.last()) } ?: "--"
    private fun stepsPart() = ((s.steps?.last() ?: 0) / s.stepGoal.toFloat()).coerceIn(0f, 1f)
    private fun goal() = if (s.steps == null) "tap to allow" else "of %,d".format(s.stepGoal)
    private fun month() = s.today.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.ENGLISH)
    private fun batteryNote() = if (s.charging) "Charging" else "Battery"
    private fun daysNote() = when (daysLeft(o, s)) {
        0L -> "it's today"
        1L -> "day to go"
        else -> "days to go"
    }

    /** Calls back for each day of the month with its place in the grid. */
    private inline fun month(draw: (day: Int, x: Float, y: Float, weekend: Boolean) -> Unit) {
        val offset = s.today.withDayOfMonth(1).dayOfWeek.value - 1
        val length = s.today.lengthOfMonth()
        val step = if (offset + length > 35) 44f else 56f
        for (day in 1..length) {
            val i = day - 1 + offset
            draw(day, 62f + i % 7 * 57, 190f + i / 7 * step, i % 7 > 4)
        }
    }

    // ---- Minimal ----

    private fun minimal() {
        val square = o.spec.kind != Kind.WEATHER && o.spec.kind != Kind.SEARCH
        val f = when {
            square -> square()
            o.spec.kind == Kind.WEATHER -> Frame(width, height, 668f, 396f, stretch = true)
            else -> Frame(width, height, 500f, 150f, stretch = true)
        }
        if (o.dark) card(f, if (square) 48f else 44f, Color.rgb(22, 22, 22))
        c.save()
        f.apply(c)
        when (o.spec.kind) {
            Kind.WEATHER -> minimalWeather(f)
            Kind.SEARCH -> search(f)
            Kind.DIGITAL -> {
                f.live(42f, 208f, 172f, WHITE, hours(), "sans-serif", bold = true)
                f.live(42f, 350f, 172f, SOFT, "mm", "sans-serif-light")
                f.live(46f, 412f, 22f, SOFT, "EEEE d", "sans-serif-medium", caps = true, spacing = .18f)
            }
            Kind.ANALOG -> for (i in 0 until 12) {
                val t = Math.toRadians(i * 30.0)
                val dx = cos(t).toFloat()
                val dy = sin(t).toFloat()
                val from = if (i % 3 == 0) 170 else 182
                pen.line(MID + from * dx, MID + from * dy, MID + 194 * dx, MID + 194 * dy,
                    if (i % 3 == 0) 4.5f else 3f, if (i % 3 == 0) WHITE else SOFT)
            }
            Kind.STEPS -> {
                label("STEPS")
                pen.text(44f, 220f, stepsToday(), 92f, 500, WHITE, room = 377f)
                pen.text(46f, 262f, goal(), 23f, 500, SOFT)
                val week = s.steps ?: List(7) { 0 }
                val top = maxOf(week.max(), s.stepGoal / 2, 1)
                week.forEachIndexed { i, n ->
                    val x = 52f + i * 60
                    pen.line(x, 412f, x, 412f - 96f * n / top, 8f, if (i == 6) WHITE else TRACK)
                }
            }
            Kind.BATTERY -> {
                label(if (s.charging) "CHARGING" else "BATTERY")
                val w = pen.text(44f, 235f, "${s.battery}", 120f, 500, WHITE)
                pen.text(44f + w + 12, 235f, "%", 50f, 400, SOFT)
                for (i in 0 until 10) {
                    val x = 44f + i * 38.6f
                    pen.rect(x, 340f, x + 29, 410f, 3f, if (i < (s.battery + 5) / 10) WHITE else TRACK)
                }
            }
            Kind.CALENDAR -> {
                pen.text(48f, 76f, month().uppercase(), 26f, 600, WHITE, spacing = .12f)
                calendar(SOFT, WHITE, WHITE, Color.rgb(12, 12, 12))
            }
            Kind.COUNTDOWN -> {
                label(o.title.uppercase())
                pen.text(38f, 290f, "${daysLeft(o, s)}", 190f, 300, WHITE, room = 390f)
                pen.text(46f, 345f, daysNote(), 25f, 500, SOFT)
                val filled = 12 - min(11, daysLeft(o, s).toInt() / 30)
                for (i in 0 until 12) pen.dot(50f + i * 33, 405f, 5.5f, if (i < filled) WHITE else TRACK)
            }
        }
        c.restore()
    }

    private fun label(s: String) = pen.text(46f, 80f, s, 21f, 600, SOFT, spacing = .18f, room = 373f)

    private fun calendar(dim: Int, text: Int, mark: Int, onMark: Int, scallop: Boolean = false) {
        "MTWTFSS".forEachIndexed { i, d ->
            pen.text(62f + i * 57, 136f, "$d", 20f, 600, dim, Align.CENTER, middle = true)
        }
        month { day, x, y, weekend ->
            val now = day == s.today.dayOfMonth
            if (now) pen.path(if (scallop) pen.scallop(x, y, 25f, 8, .09f) else pen.circle(x, y, 25f), mark)
            pen.text(x, y, "$day", 24f, if (now) 700 else 500,
                if (now) onMark else if (weekend) dim else text, Align.CENTER, middle = true)
        }
    }

    private fun minimalWeather(f: Frame) {
        val right = f.w - 24
        val w = s.weather
        pen.text(22f, 58f, o.title, 48f, 600, WHITE, room = right - 94)
        val sky = (w?.let { WeatherText.condition(it.code) } ?: waiting()).replace("'", "''")
        f.live(24f, 89f, 20f, LIGHT, "EEE, " + (if (s.clock24) "HH.mm" else "h.mm") + "' , $sky'",
            "sans-serif-medium", right = right)
        if (w != null) pen.lineIcon(right - 46, 32f, w.code, w.isDay, WHITE, GREY)

        for (row in 0..4) {
            val y = 157f + row * 21.5f
            val path = Path().apply { moveTo(26f, y) }
            for (i in 1..112) path.lineTo(26f + i, y - 3.6f * sin(i / 112f * 7 * Math.PI).toFloat())
            pen.outline(path, 4f, Color.rgb(165, 165, 165))
        }

        // Right column: left-aligned, its widest line touching the right edge
        val stats = listOf(
            "Humidity : " + (w?.let { "${it.humidity}%" } ?: "--"),
            "Wind Speed : " + (w?.let { WeatherText.wind(it.windKmh, s.fahrenheit) } ?: "--"),
            "Air : " + WeatherText.air(w?.aqi),
        )
        val small = pen.paint(19.5f, 500, LIGHT)
        val column = right - stats.maxOf { small.measureText(it) }
        stats.forEachIndexed { i, t -> pen.text(column, 171f + 35 * i, t, 19.5f, 500, LIGHT) }

        // Temperature, with the unit in use brighter than the other one
        val units = pen.paint(21f, 500, WHITE).measureText("°F | °C")
        var x = 158 + pen.text(152f, 247f, w?.let { WeatherText.degrees(it.celsius, s.fahrenheit) } ?: "--",
            134f, 500, WHITE, room = column - 178 - units)
        for ((part, on) in listOf("°F" to s.fahrenheit, " | " to false, "°C" to !s.fahrenheit)) {
            x += pen.text(x, 171f, part, 21f, 500, if (on) WHITE else SOFT)
        }

        val at = 24 + (right - 24) * s.battery / 100f
        pen.rect(24f, 297f, right, 303f, 0f, GREY)
        pen.rect(24f, 297f, at, 303f, 0f, WHITE)
        val m = at.coerceIn(32f, right - 8)
        pen.path(Path().apply {
            moveTo(m - 8, 290f); lineTo(m + 8, 290f); lineTo(m + 8, 309f)
            lineTo(m, 320f); lineTo(m - 8, 309f); close()
        }, WHITE)
        pen.text(24f, 371f, (if (s.charging) "CHARGING " else "BATTERY ") + "${s.battery}%", 18.5f, 500, LIGHT)
        pen.text(right, 371f, WeatherText.greeting(s.hour), 18.5f, 600, LIGHT, Align.RIGHT, spacing = .2f)
    }

    private fun search(f: Frame) {
        val right = f.w - 24
        val w = s.weather
        val sky = if (w != null) WeatherText.condition(w.code) else waiting()
        val skyLeft = right - pen.text(right, 118f, sky.uppercase(), 26f, 700, Color.WHITE, Align.RIGHT,
            font = "manrope", room = f.w - 210)
        var x = right
        if (w != null) {
            if (w.code == 2 || w.code == 3) pen.path(pen.cloud(right - 47, 37f, 1.12f), Color.WHITE)
            else pen.lineIcon(right - 46, 35f, w.code, w.isDay, Color.WHITE, GREY)
            x -= 58
            x -= pen.text(x, 69f, if (s.fahrenheit) "F" else "C", 14f, 700, Color.WHITE, Align.RIGHT, font = "manrope") + 1
            x -= pen.text(x, 69f, temp(w.celsius), 35f, 700, Color.WHITE, Align.RIGHT, font = "manrope")
        }
        pen.dot(33f, 42f, 9f, Color.WHITE)
        pen.ring(59f, 42f, 11.5f, 4f, 1f, Color.WHITE)
        pen.text(86f, 51f, o.title, 26f, 500, Color.WHITE, room = min(x, skyLeft) - 106, font = "manrope")
        f.live(23f, 118f, 54f, Color.WHITE, time(), "sans-serif-condensed", bold = true, right = skyLeft - 8)
    }

    // ---- Material You: the phone's own colours on Android 12 and newer ----

    private fun color(id: Int) = context.getColor(id)

    private fun material() {
        val main = color(R.color.m_main)
        val soft = color(R.color.m_soft)
        val pale = color(R.color.m_pale)
        val ink = color(R.color.m_ink)
        val kind = o.spec.kind
        if (kind == Kind.WEATHER) return wideWeather(84f, soft, soft, ink, color(R.color.m_dim), main, pale, main)
        val f = square()
        when (kind) {
            Kind.DIGITAL -> card(f, 84f, main)
            Kind.ANALOG -> Unit
            Kind.STEPS -> card(f, 84f, color(R.color.m_third_soft))
            Kind.COUNTDOWN -> card(f, 84f, color(R.color.m_second_soft))
            else -> card(f, 84f, soft)
        }
        if (kind == Kind.BATTERY) liquidCard(f, color(R.color.m_mid))
        c.save()
        f.apply(c)
        when (kind) {
            Kind.DIGITAL -> {
                f.live(0f, 212f, 196f, soft, hours(), "sans-serif-black", center = true)
                f.live(0f, 372f, 196f, color(R.color.m_third_soft), "mm", "sans-serif-black", center = true)
                f.live(0f, 425f, 28f, soft, "EEE, d MMM", "sans-serif-medium", center = true)
            }
            Kind.ANALOG -> pen.path(pen.scallop(MID, MID, 217f), soft)
            Kind.STEPS -> {
                val third = color(R.color.m_third)
                pen.ring(MID, MID, 162f, 42f, 1f, color(R.color.m_third_mid))
                pen.ring(MID, MID, 162f, 42f, stepsPart(), third)
                val onThird = color(R.color.m_third_ink)
                pen.text(MID, 250f, stepsToday(), 68f, 700, onThird, Align.CENTER, room = 250f)
                pen.text(MID, 292f, if (s.steps == null) "tap to allow" else "steps", 27f, 500, onThird, Align.CENTER)
            }
            Kind.BATTERY -> {
                pen.text(MID, 315f, "${s.battery}%", 118f, 700, ink, Align.CENTER)
                pen.text(MID, 368f, batteryNote(), 30f, 500, ink, Align.CENTER)
            }
            Kind.CALENDAR -> {
                pen.text(48f, 76f, month(), 30f, 700, main)
                calendar(color(R.color.m_dim), ink, main, soft, scallop = true)
            }
            Kind.COUNTDOWN -> countdown(color(R.color.m_second_ink), 700)
            else -> Unit
        }
        c.restore()
    }

    /** Fills the card with liquid up to the battery level. */
    private fun liquidCard(f: Frame, color: Int) {
        val r = 84 * f.scale
        val top = height * (1 - s.battery / 100f)
        c.save()
        c.clipPath(Path().apply {
            addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, Path.Direction.CW)
        })
        pen.path(wave(0f, width.toFloat(), top, height.toFloat(), 12 * f.scale, 37 * f.scale, 0f), color)
        c.restore()
    }

    private fun wave(l: Float, r: Float, top: Float, bottom: Float, high: Float, long: Float, phase: Float) =
        Path().apply {
            moveTo(l, bottom)
            var x = l
            while (x <= r) {
                lineTo(x, top + high * sin(x / long + phase))
                x += long / 12
            }
            lineTo(r, bottom)
            close()
        }

    private fun countdown(color: Int, weight: Int) {
        pen.text(48f, 86f, o.title, 34f, 600, color, room = 369f)
        pen.text(40f, 340f, "${daysLeft(o, s)}", 240f, weight, color, room = 385f)
        pen.text(48f, 410f, daysNote(), 30f, 500, color)
    }

    /** Material and iOS share this layout. */
    private fun wideWeather(radius: Float, top: Int, bottom: Int, text: Int, dim: Int, cloud: Int, pill: Int?, pillOn: Int) {
        val f = Frame(width, height, 760f, 370f, stretch = true)
        card(f, radius, top, bottom)
        c.save()
        f.apply(c)
        val right = f.w - 50
        val w = s.weather
        pen.text(50f, 68f, s.city.ifEmpty { "Weather" }, 34f, 600, text, room = f.w - 260)
        if (w == null) {
            pen.text(48f, 168f, "--°", 100f, if (pill == null) 300 else 600, text)
            pen.text(50f, 270f, waiting(), 30f, 500, dim)
        } else {
            pen.text(48f, 172f, temp(w.celsius), 100f, if (pill == null) 300 else 600, text)
            pen.flatIcon(right - 100, 24f, 2.1f, w.code, w.isDay, cloud, Color.rgb(255, 204, 60))
            pen.text(right, 168f, WeatherText.condition(w.code), 25f, 500, dim, Align.RIGHT)
            hours(w, 50f, f.w - 50) { i, x, step, hour ->
                val on = if (pill != null && i == 0) top else null
                if (pill != null) {
                    val half = min(52f, step / 2 - 6)
                    pen.rect(x - half, 205f, x + half, 342f, half, if (i == 0) pillOn else pill)
                }
                pen.text(x, 243f, if (i == 0) "Now" else "%02d".format(hour.hour), 22f, 500, on ?: dim, Align.CENTER)
                pen.flatIcon(x - 19, 253f, .82f, hour.code, isDay(hour.hour), on ?: cloud, Color.rgb(255, 204, 60))
                pen.text(x, 327f, temp(hour.celsius), 26f, 600, on ?: text, Align.CENTER)
            }
        }
        c.restore()
    }

    private fun isDay(hour: Int) = hour in 6..18

    private inline fun hours(w: Weather, left: Float, right: Float, draw: (Int, Float, Float, Hour) -> Unit) {
        val step = (right - left) / w.hours.size
        w.hours.forEachIndexed { i, h -> draw(i, left + step * (i + .5f), step, h) }
    }

    // ---- iOS style ----

    private fun ios() {
        val black = Color.rgb(28, 28, 30)
        val ink = Color.rgb(20, 20, 22)
        val dim = Color.rgb(138, 138, 142)
        val red = Color.rgb(255, 59, 48)
        val kind = o.spec.kind
        if (kind == Kind.WEATHER) {
            val day = s.weather?.isDay ?: true
            return wideWeather(66f,
                if (day) Color.rgb(52, 120, 200) else Color.rgb(16, 22, 52),
                if (day) Color.rgb(120, 180, 235) else Color.rgb(58, 74, 124),
                Color.WHITE, Color.rgb(225, 236, 250), Color.WHITE, null, 0)
        }
        val f = square()
        when (kind) {
            Kind.DIGITAL, Kind.ANALOG, Kind.STEPS -> card(f, 66f, black)
            Kind.COUNTDOWN -> card(f, 66f, Color.rgb(255, 95, 109), Color.rgb(255, 160, 90))
            else -> card(f, 66f, Color.WHITE)
        }
        c.save()
        f.apply(c)
        when (kind) {
            Kind.DIGITAL -> {
                f.live(0f, 120f, 28f, red, "EEEE", "sans-serif", bold = true, center = true, caps = true)
                f.live(0f, 280f, 146f, Color.WHITE, time(), "sans-serif-medium", center = true)
                f.live(0f, 362f, 30f, Color.rgb(165, 165, 170), "d MMMM", "sans-serif", center = true)
            }
            Kind.ANALOG -> {
                pen.dot(MID, MID, 196f, Color.WHITE)
                for (i in 1..12) {
                    val t = Math.toRadians(i * 30 - 90.0)
                    pen.text(MID + 160 * cos(t).toFloat(), MID + 160 * sin(t).toFloat(), "$i", 37f, 600, ink,
                        Align.CENTER, middle = true)
                }
            }
            Kind.STEPS -> {
                val green = Color.rgb(166, 255, 0)
                pen.ring(MID, MID, 162f, 40f, 1f, Color.rgb(45, 65, 10))
                pen.ring(MID, MID, 162f, 40f, stepsPart(), green)
                pen.text(MID, 248f, stepsToday(), 64f, 700, Color.WHITE, Align.CENTER, room = 250f)
                pen.text(MID, 290f, if (s.steps == null) "tap to allow" else "steps", 26f, 500,
                    Color.rgb(165, 165, 170), Align.CENTER)
            }
            Kind.BATTERY -> {
                val level = if (s.battery <= 20 && !s.charging) red else Color.rgb(52, 199, 89)
                pen.ring(MID, 200f, 112f, 26f, 1f, Color.rgb(229, 229, 234))
                pen.ring(MID, 200f, 112f, 26f, s.battery / 100f, level)
                val phone = pen.round(MID - 30, 148f, MID + 30, 252f, 13f)
                pen.outline(phone, 7f, ink)
                pen.line(MID - 9, 236f, MID + 9, 236f, 4f, ink)
                pen.text(MID, 398f, "${s.battery}%", 62f, 600, ink, Align.CENTER)
                pen.text(MID, 432f, batteryNote(), 22f, 500, dim, Align.CENTER)
            }
            Kind.CALENDAR -> {
                pen.text(48f, 76f, month().uppercase(), 27f, 700, red)
                calendar(dim, ink, red, Color.WHITE)
            }
            Kind.COUNTDOWN -> countdown(Color.WHITE, 700)
            else -> Unit
        }
        c.restore()
    }

    // ---- Glass ----

    private fun glass() {
        pen.textShadow = true
        if (o.spec.kind == Kind.WEATHER) return glassWeather()
        val f = square(GLASS_MARGIN)
        c.save()
        f.apply(c)
        when (o.spec.kind) {
            Kind.DIGITAL -> {
                pen.glass(pen.round(0f, 0f, BOX, 225f, 84f))
                pen.glass(pen.round(0f, 240f, BOX, BOX, 84f), tint = Color.rgb(255, 190, 225))
                f.live(0f, 186f, 206f, Color.WHITE, hours(), "sans-serif", bold = true, center = true)
                f.live(0f, 426f, 206f, Color.rgb(255, 226, 240), "mm", "sans-serif", bold = true, center = true)
            }
            Kind.ANALOG -> {
                pen.glass(pen.circle(MID, MID, MID), edge = 18f)
                pen.glass(pen.circle(MID, MID, 178f), density = .7f, edge = 8f, shadow = false)
                for (i in 0 until 12) {
                    val t = Math.toRadians(i * 30 - 90.0)
                    val x = MID + 205 * cos(t).toFloat()
                    val y = MID + 205 * sin(t).toFloat()
                    if (i % 3 == 0) pen.text(x, y, "${if (i == 0) 12 else i}", 36f, 700, Color.WHITE, Align.CENTER, middle = true)
                    else pen.dot(x, y, 5f, Color.WHITE)
                }
            }
            Kind.STEPS -> glassSteps()
            Kind.BATTERY -> glassBattery()
            Kind.CALENDAR -> {
                pen.glass(pen.round(0f, 0f, BOX, BOX, 96f))
                pen.text(48f, 76f, month(), 32f, 600, LILAC)
                val w = pen.text(42f, 262f, "${s.today.dayOfMonth}", 196f, 700, Color.WHITE)
                pen.text(60f + w, 256f, s.today.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), 46f, 500, LILAC)
                val monday = s.today.minusDays(s.today.dayOfWeek.value - 1L)
                for (i in 0 until 7) {
                    val x = 60f + i * 57.5f
                    val day = monday.plusDays(i.toLong())
                    pen.text(x, 345f, "MTWTFSS"[i].toString(), 20f, 600, LILAC, Align.CENTER)
                    if (day == s.today) pen.sphere(x, 392f, 27f, Color.rgb(255, 170, 120), PINK)
                    else pen.glass(pen.circle(x, 392f, 25f), density = .8f, edge = 5f, shadow = false)
                    pen.text(x, 392f, "${day.dayOfMonth}", 22f, 700, Color.WHITE, Align.CENTER, middle = true)
                }
            }
            Kind.COUNTDOWN -> {
                pen.sphere(372f, 92f, 78f, Color.rgb(255, 180, 110), PINK)
                pen.sphere(72f, 392f, 54f, Color.rgb(120, 220, 255), Color.rgb(60, 90, 255))
                pen.glass(pen.circle(MID, 240f, 205f), density = 1.1f, edge = 20f)
                pen.shine(98f, 62f, 242f, 128f, 30f, 120)
                pen.text(MID, 290f, "${daysLeft(o, s)}", 200f, 700, Color.WHITE, Align.CENTER, room = 320f)
                pen.text(MID, 334f, daysNote(), 24f, 500, LILAC, Align.CENTER)
                pen.text(MID, 368f, o.title, 28f, 600, Color.WHITE, Align.CENTER, room = 290f)
            }
            else -> Unit
        }
        c.restore()
    }

    private fun glassSteps() {
        val tube = pen.circle(MID, MID, MID).apply { op(pen.circle(MID, MID, 140f), Path.Op.DIFFERENCE) }
        pen.glass(tube, density = .85f, edge = 9f)
        pen.path(pen.circle(MID, MID, 139f), Color.argb(40, 24, 12, 64))
        val part = stepsPart()
        if (part > 0f) {
            val line = Path().apply { addArc(MID - 187, MID - 187, MID + 187, MID + 187, -90f, 360 * min(part, .999f)) }
            val liquid = Path()
            Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = 50f
                strokeCap = Paint.Cap.ROUND
            }.getFillPath(line, liquid)
            pen.glow(liquid, Color.argb(150, 255, 110, 150), 22f)
            pen.gradient(liquid, Color.rgb(255, 205, 110), PINK)
            if (part > .04f) {
                val light = Path().apply { addArc(MID - 199, MID - 199, MID + 199, MID + 199, -86f, 360 * min(part, .999f) - 8) }
                val shine = Path()
                Paint().apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 7f
                    strokeCap = Paint.Cap.ROUND
                }.getFillPath(light, shine)
                pen.glow(shine, Color.argb(190, 255, 255, 255), 5f)
            }
        }
        pen.text(MID, 246f, stepsToday(), 80f, 700, Color.WHITE, Align.CENTER, room = 240f)
        pen.text(MID, 290f, goal(), 26f, 500, LILAC, Align.CENTER)
    }

    private fun glassBattery() {
        pen.glass(pen.circle(MID, MID, MID), density = .8f, edge = 20f)
        val r = 212f
        val top = MID + r - 2 * r * s.battery / 100f
        val low = s.battery <= 20 && !s.charging
        val a = if (low) Color.rgb(255, 170, 120) else Color.rgb(110, 255, 190)
        val b = if (low) Color.rgb(235, 50, 80) else Color.rgb(0, 150, 170)
        c.save()
        c.clipPath(pen.circle(MID, MID, r))
        pen.gradient(wave(MID - r, MID + r, top - 10, MID + r, 12f, 46f, 2.2f), a, b, 115)
        pen.gradient(wave(MID - r, MID + r, top + 6, MID + r, 12f, 46f, 0f), a, b, 225)
        for ((x, y, size) in listOf(Triple(-120f, 75f, 9f), Triple(-90f, 125f, 14f), Triple(110f, 105f, 11f), Triple(60f, 160f, 8f))) {
            if (MID + y - size > top + 24) pen.glass(pen.circle(MID + x, MID + y, size), edge = 3f, shadow = false)
        }
        c.restore()
        pen.shine(86f, 40f, 246f, 108f, 34f, 120)
        pen.text(MID, 272f, "${s.battery}%", 114f, 700, Color.WHITE, Align.CENTER)
        pen.text(MID, 320f, batteryNote(), 28f, 500, Color.WHITE, Align.CENTER)
    }

    private fun glassWeather() {
        val f = Frame(width, height, 760f, 370f, GLASS_MARGIN, stretch = true)
        c.save()
        f.apply(c)
        pen.glass(pen.round(0f, 0f, f.w, f.h, 90f))
        val w = s.weather
        pen.text(54f, 72f, s.city.ifEmpty { "Weather" }, 34f, 600, Color.WHITE, room = f.w - 330)
        if (w == null) {
            pen.text(48f, 186f, "--°", 120f, 600, Color.WHITE)
            pen.text(54f, 280f, waiting(), 30f, 500, LILAC)
        } else {
            val width = pen.text(48f, 186f, temp(w.celsius), 122f, 600, Color.WHITE)
            pen.text(66 + width, 140f, WeatherText.condition(w.code), 26f, 500, LILAC, room = f.w - 340 - width)
            pen.text(66 + width, 176f, "H ${temp(w.high)}   L ${temp(w.low)}", 26f, 500, LILAC, room = f.w - 340 - width)
            val x = f.w - 250
            if (w.code in 0..3) {
                if (w.code < 3) {
                    if (w.isDay) pen.sphere(x + 142, 86f, 56f, Color.rgb(255, 226, 120), Color.rgb(255, 140, 40))
                    else pen.sphere(x + 142, 86f, 50f, Color.rgb(236, 236, 255), Color.rgb(150, 150, 220))
                }
                if (w.code > 0) pen.glass(pen.cloud(x, 58f, 4.2f), density = 1.7f, edge = 8f)
            } else {
                pen.flatIcon(x + 40, 42f, 3f, w.code, w.isDay, Color.WHITE, Color.WHITE)
            }
            hours(w, 38f, f.w - 38) { i, mid, step, hour ->
                val half = step / 2 - 7
                pen.glass(pen.round(mid - half, 224f, mid + half, 336f, min(50f, half)),
                    density = if (i == 0) 1.6f else .55f, edge = 6f, shadow = false)
                pen.text(mid, 266f, if (i == 0) "Now" else "%02d".format(hour.hour), 24f, 500, LILAC, Align.CENTER)
                pen.text(mid, 311f, temp(hour.celsius), 34f, 600, Color.WHITE, Align.CENTER, room = 2 * half - 12)
            }
        }
        c.restore()
    }

    companion object {
        const val BOX = 465f
        const val MID = BOX / 2
        const val GLASS_MARGIN = 16f
        private val WHITE = Color.rgb(245, 245, 245)
        private val LIGHT = Color.rgb(222, 222, 222)
        private val GREY = Color.rgb(115, 115, 115)
        private val SOFT = Color.argb(180, 255, 255, 255)
        private val TRACK = Color.argb(75, 255, 255, 255)
        private val LILAC = Color.rgb(238, 232, 255)
        private val PINK = Color.rgb(255, 60, 140)

        fun daysLeft(o: WidgetOptions, s: Shared) = ChronoUnit.DAYS.between(s.today, o.date).coerceAtLeast(0)

        /** Hour, minute and second hand, all pointing up. */
        fun hands(style: Style) = when (style) {
            Style.MINIMAL -> intArrayOf(R.drawable.hour_minimal, R.drawable.minute_minimal, R.drawable.second_minimal)
            Style.MATERIAL -> intArrayOf(R.drawable.hour_material, R.drawable.minute_material, R.drawable.second_material)
            Style.IOS -> intArrayOf(R.drawable.hour_ios, R.drawable.minute_ios, R.drawable.second_ios)
            Style.GLASS -> intArrayOf(R.drawable.hour_glass, R.drawable.minute_glass, R.drawable.second_glass)
        }
    }
}
