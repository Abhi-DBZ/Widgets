package com.abhidbz.widgets.weather

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.text.TextPaint
import com.abhidbz.widgets.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the widget. Launchers don't load an app's own fonts, so the text is painted here.
 * Coordinates are in design units: at least [MIN_W] x [H], scaled to fit the widget. Extra
 * width goes between the left and right columns, extra height is split above and below.
 */
class WeatherRenderer(context: Context) {
    /** Where the live date line goes, in bitmap pixels. */
    class DateLine(val left: Float, val baseline: Float, val right: Float, val textSize: Float)
    class Result(val bitmap: Bitmap, val dateLine: DateLine)

    private val medium: Typeface = context.resources.getFont(R.font.montserrat_medium)
    private val bold: Typeface = context.resources.getFont(R.font.montserrat_semibold)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun render(width: Int, height: Int, s: WidgetSettings, w: Weather?, battery: Int, hour: Int): Result {
        val scale = min(width / MIN_W, height / H)
        val right = width / scale - PAD
        val top = (height / scale - H) / 2
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        if (s.darkBackground) {
            fill.color = PANEL
            val r = 44 * scale
            c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, fill)
        }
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
        val shown = if (p.measureText(title) <= room + 1) title else
            title.take(p.breakText(title, true, room - p.measureText("…"), null)).trimEnd() + "…"
        c.drawText(shown, PAD - 2, 58f, p)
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
        const val PAD = 24f
        val PANEL = Color.rgb(22, 22, 22)
        val WHITE = Color.rgb(245, 245, 245)
        val LIGHT = Color.rgb(222, 222, 222)
        val GREY = Color.rgb(165, 165, 165)
        val DIM = Color.rgb(135, 135, 135)
        val GREY_DARK = Color.rgb(115, 115, 115)
    }
}
