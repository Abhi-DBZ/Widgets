package com.abhidbz.widgets.weather

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.text.TextPaint
import com.abhidbz.widgets.Design
import com.abhidbz.widgets.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the widgets. Launchers don't load an app's own fonts, so the text is painted here.
 * Coordinates are in design units: at least a minimum width x height, scaled to fit the widget. Extra
 * width goes between the left and right columns, extra height is split above and below.
 */
class WeatherRenderer(context: Context) {
    /** Where the live date line goes, in bitmap pixels. */
    class DateLine(
        val left: Float, val baseline: Float, val right: Float, val textSize: Float, val typeface: Typeface,
    )
    class Result(val bitmap: Bitmap, val dateLine: DateLine)

    private val medium: Typeface = context.resources.getFont(R.font.montserrat_medium)
    private val bold: Typeface = context.resources.getFont(R.font.montserrat_semibold)
    private val manrope: Typeface = Typeface.Builder(context.assets, "manrope.ttf")
        .setFontVariationSettings("'wght' 500").build()
    private val manropeBold: Typeface = Typeface.Builder(context.assets, "manrope.ttf")
        .setFontVariationSettings("'wght' 700").build()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun render(
        design: Design, width: Int, height: Int, s: WidgetSettings, w: Weather?, battery: Int, hour: Int,
    ) = when (design) {
        Design.WEATHER -> weather(width, height, s, w, battery, hour)
        Design.SEARCH -> search(width, height, s, w)
    }

    private fun background(c: Canvas, width: Int, height: Int, r: Float) {
        fill.color = PANEL
        c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, fill)
    }

    /** Label and time on the left, temperature and conditions on the right. */
    private fun search(width: Int, height: Int, s: WidgetSettings, w: Weather?): Result {
        val scale = min(width / SEARCH_MIN_W, height / SEARCH_H)
        val right = width / scale - PAD
        val top = (height / scale - SEARCH_H) / 2
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        if (s.darkBackground) background(c, width, height, min(44 * scale, height / 2f))
        c.scale(scale, scale)
        c.translate(0f, top)

        // Right column, aligned to the right edge
        val strong = text(manropeBold, 26f, Color.WHITE)
        val condition = when {
            w != null -> WeatherText.condition(w.code).uppercase()
            s.city.isEmpty() -> "TAP TO SET CITY"
            else -> ""
        }
        val conditionLeft = right - strong.measureText(condition)
        c.drawText(condition, conditionLeft, 118f, strong)
        var x = right
        if (w != null) {
            if (w.code == 2 || w.code == 3) cloud(c, right - 47, 37f, 1.12f, Color.WHITE)
            else icon(c, w, right - 46, 35f)
            x -= 46 + 12
            val unit = text(manropeBold, 14f, Color.WHITE)
            val letter = if (s.fahrenheit) "F" else "C"
            x -= unit.measureText(letter)
            c.drawText(letter, x, 69f, unit)
            val degrees = WeatherText.temperature(w, s.fahrenheit) + "°"
            val number = text(manropeBold, 35f, Color.WHITE)
            x -= number.measureText(degrees) + 1
            c.drawText(degrees, x, 69f, number)
        }

        // Left column
        fill.color = Color.WHITE
        c.drawCircle(PAD + 9, 42f, 9f, fill)
        line.color = Color.WHITE
        line.strokeWidth = 4f
        c.drawCircle(PAD + 35, 42f, 11.5f, line)
        val label = text(manrope, 26f, Color.WHITE)
        val labelLeft = PAD + 62
        c.drawText(cut(s.title, label, min(x, conditionLeft) - 20 - labelLeft), labelLeft, 51f, label)

        return Result(bitmap, DateLine(
            (PAD - 1) * scale, (top + 118) * scale, (conditionLeft - 8) * scale, 54 * scale,
            Typeface.create("sans-serif-condensed", Typeface.BOLD),
        ))
    }

    private fun cut(text: String, p: Paint, room: Float) = if (p.measureText(text) <= room + 1) text else
        text.take(p.breakText(text, true, room - p.measureText("…"), null)).trimEnd() + "…"

    private fun weather(width: Int, height: Int, s: WidgetSettings, w: Weather?, battery: Int, hour: Int): Result {
        val scale = min(width / MIN_W, height / H)
        val right = width / scale - PAD
        val top = (height / scale - H) / 2
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        if (s.darkBackground) background(c, width, height, 44 * scale)
        c.scale(scale, scale)
        c.translate(0f, top)

        title(c, s.title, right - 70 - PAD)
        if (w != null) icon(c, w, right - 46, 32f)
        waves(c)

        // Right column: left-aligned, its widest line touching the right edge
        val small = text(medium, 19.5f, LIGHT)
        val stats = listOf(
            "Humidity : " + (w?.let { "${it.humidity}%" } ?: "--"),
            "Wind Speed : " + (w?.let { WeatherText.wind(it, s.fahrenheit) } ?: "--"),
            "Air : " + WeatherText.air(w?.aqi),
        )
        val column = right - stats.maxOf { small.measureText(it) }

        // Temperature, with the unit in use brighter than the other one
        val degrees = w?.let { WeatherText.temperature(it, s.fahrenheit) } ?: "--"
        val big = text(medium, 134f, WHITE)
        // Three digits shrink a little instead of running into the right column
        val room = column - 20 - 152 - 6 - text(medium, 21f, WHITE).measureText("°F | °C")
        big.textSize *= min(1f, room / big.measureText(degrees))
        c.drawText(degrees, 152f, 247f, big)
        var x = 152 + big.measureText(degrees) + 6
        for ((part, on) in listOf("°F" to s.fahrenheit, " | " to false, "°C" to !s.fahrenheit)) {
            val p = text(medium, 21f, if (on) WHITE else DIM)
            c.drawText(part, x, 171f, p)
            x += p.measureText(part)
        }

        stats.forEachIndexed { i, t -> c.drawText(t, column, 171f + 35 * i, small) }

        slider(c, right, battery)
        c.drawText("BATTERY $battery%", PAD, 371f, text(medium, 18.5f, LIGHT))
        val greeting = text(bold, 18.5f, LIGHT).apply { letterSpacing = .2f }
        val words = WeatherText.greeting(hour)
        // Half of the letter spacing comes after the last letter
        c.drawText(words, right - greeting.measureText(words) + .1f * 18.5f, 371f, greeting)

        return Result(bitmap, DateLine(
            PAD * scale, (top + 89) * scale, (right - 60) * scale, 20 * scale,
            Typeface.create("sans-serif-medium", Typeface.NORMAL),
        ))
    }

    private fun text(font: Typeface, size: Float, color: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font
        textSize = size
        this.color = color
    }

    /** Long titles shrink first and are cut with an ellipsis after that. */
    private fun title(c: Canvas, title: String, room: Float) {
        val p = text(bold, 48f, WHITE)
        val wide = p.measureText(title)
        if (wide > room) p.textSize = (48f * room / wide).coerceAtLeast(28f)
        c.drawText(cut(title, p, room), PAD - 2, 58f, p)
    }

    private fun waves(c: Canvas) {
        line.color = GREY
        line.strokeWidth = 4f
        for (row in 0..4) {
            val y = 155f + row * 21.5f
            val path = Path().apply { moveTo(PAD + 2, y + 2) }
            for (i in 1..112) {
                path.lineTo(PAD + 2 + i, y + 3.6f * -sin((i / 112f * 3.5f * 2 * Math.PI).toFloat()) + 2)
            }
            c.drawPath(path, line)
        }
    }

    private fun slider(c: Canvas, right: Float, battery: Int) {
        val y = 300f
        val x = PAD + (right - PAD) * battery.coerceIn(0, 100) / 100f
        fill.color = GREY_DARK
        c.drawRect(PAD, y - 3, right, y + 3, fill)
        fill.color = WHITE
        c.drawRect(PAD, y - 3, x, y + 3, fill)
        val m = x.coerceIn(PAD + 8, right - 8)
        c.drawPath(Path().apply {
            moveTo(m - 8, y - 10); lineTo(m + 8, y - 10); lineTo(m + 8, y + 9)
            lineTo(m, y + 20); lineTo(m - 8, y + 9); close()
        }, fill)
    }

    // ---- 46 x 44 weather icon ----

    private fun icon(c: Canvas, w: Weather, x: Float, y: Float) {
        c.save()
        c.translate(x, y)
        when (w.code) {
            0 -> if (w.isDay) sun(c, 23f, 22f, 10f) else moon(c, 23f, 22f, 16f)
            1 -> {
                if (w.isDay) sun(c, 31f, 14f, 7f) else moon(c, 32f, 13f, 11f)
                cloud(c, 0f, 13f, 1f, GREY_DARK)
            }
            2, 3 -> {
                cloud(c, 25f, -1f, .46f, WHITE)
                cloud(c, 0f, 5f, 1.08f, GREY_DARK)
                cloud(c, 4f, 26f, .62f, WHITE)
            }
            45, 48 -> {
                line.color = WHITE; line.strokeWidth = 3.5f
                for (i in 0..3) c.drawLine(4f + i % 2 * 6, 8f + i * 9, 36f + i % 2 * 6, 8f + i * 9, line)
            }
            else -> {
                cloud(c, 1f, 0f, 1.05f, GREY_DARK)
                line.color = WHITE; line.strokeWidth = 3f
                fill.color = WHITE
                when (w.code) {
                    in 71..77, 85, 86 -> for (i in 0..2) c.drawCircle(11f + i * 11, 38f + i % 2 * 5, 2.6f, fill)
                    in 95..99 -> c.drawPath(Path().apply {
                        moveTo(25f, 27f); lineTo(15f, 39f); lineTo(22f, 39f); lineTo(19f, 48f)
                        lineTo(31f, 35f); lineTo(24f, 35f); close()
                    }, fill)
                    else -> for (i in 0..2) c.drawLine(13f + i * 11, 36f, 10f + i * 11, 44f, line)
                }
            }
        }
        c.restore()
    }

    /** About 42 x 29 at size 1, with a white outline. */
    private fun cloud(c: Canvas, x: Float, y: Float, size: Float, color: Int) {
        val shape = Path().apply { addRoundRect(1f, 14f, 41f, 29f, 7.5f, 7.5f, Path.Direction.CW) }
        for ((cx, cy, r) in listOf(Triple(12f, 15f, 8f), Triple(23f, 11f, 11f), Triple(33f, 17f, 7.5f))) {
            shape.op(Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }, Path.Op.UNION)
        }
        c.save()
        c.translate(x, y)
        c.scale(size, size)
        fill.color = color
        c.drawPath(shape, fill)
        line.color = WHITE
        line.strokeWidth = 2.4f / size
        c.drawPath(shape, line)
        c.restore()
    }

    private fun sun(c: Canvas, x: Float, y: Float, r: Float) {
        fill.color = WHITE
        c.drawCircle(x, y, r, fill)
        line.color = WHITE
        line.strokeWidth = r * .28f
        for (i in 0 until 8) {
            val a = Math.PI * i / 4
            val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
            c.drawLine(x + dx * r * 1.45f, y + dy * r * 1.45f, x + dx * r * 1.95f, y + dy * r * 1.95f, line)
        }
    }

    private fun moon(c: Canvas, x: Float, y: Float, r: Float) {
        val p = Path().apply { addCircle(x, y, r, Path.Direction.CW) }
        p.op(Path().apply { addCircle(x + r * .5f, y - r * .3f, r * .85f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
        fill.color = WHITE
        c.drawPath(p, fill)
    }

    private companion object {
        const val MIN_W = 668f
        const val H = 396f
        const val SEARCH_MIN_W = 500f
        const val SEARCH_H = 150f
        const val PAD = 24f
        val PANEL = Color.rgb(22, 22, 22)
        val WHITE = Color.rgb(245, 245, 245)
        val LIGHT = Color.rgb(222, 222, 222)
        val GREY = Color.rgb(165, 165, 165)
        val DIM = Color.rgb(135, 135, 135)
        val GREY_DARK = Color.rgb(115, 115, 115)
    }
}
