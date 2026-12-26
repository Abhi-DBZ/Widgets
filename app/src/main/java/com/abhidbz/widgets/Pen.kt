package com.abhidbz.widgets

import android.content.Context
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object Fonts {
    private val cache = ConcurrentHashMap<String, Typeface>()

    /** The fonts in assets are variable: one file has every weight. */
    fun get(context: Context, name: String, weight: Int): Typeface = cache.getOrPut("$name$weight") {
        Typeface.Builder(context.assets, "$name.ttf").setFontVariationSettings("'wght' $weight").build()
            ?: Typeface.DEFAULT
    }
}

enum class Align { LEFT, CENTER, RIGHT }

/** Drawing helpers in design units. */
class Pen(private val context: Context, val c: Canvas, private val font: String) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    /** Soft shadow behind text, so that it stays readable on glass. */
    var textShadow = false

    fun paint(size: Float, weight: Int, color: Int, spacing: Float = 0f, font: String = this.font) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Fonts.get(context, font, weight)
            textSize = size
            letterSpacing = spacing
            this.color = color
        }

    /** Draws text on a baseline and returns its width. It shrinks to fit [room], and is then cut. */
    fun text(
        x: Float, y: Float, s: String, size: Float, weight: Int, color: Int, align: Align = Align.LEFT,
        spacing: Float = 0f, room: Float = Float.MAX_VALUE, font: String = this.font, middle: Boolean = false,
    ): Float {
        val p = paint(size, weight, color, spacing, font)
        var words = s
        if (p.measureText(s) > room) {
            p.textSize = (size * room / p.measureText(s)).coerceAtLeast(size * .55f)
            if (p.measureText(s) > room + 1) {
                words = s.take(p.breakText(s, true, room - p.measureText("…"), null)).trimEnd() + "…"
            }
        }
        val width = p.measureText(words)
        val gap = spacing * p.textSize / 2 // half of the letter spacing is on each side
        val left = when (align) {
            Align.LEFT -> x - gap
            Align.CENTER -> x - width / 2
            Align.RIGHT -> x - width + gap
        }
        val base = if (middle) y - (p.fontMetrics.ascent + p.fontMetrics.descent) / 2 else y
        if (textShadow) {
            val shade = Paint(p).apply {
                this.color = Color.argb(90, 20, 10, 50)
                maskFilter = BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL)
            }
            c.drawText(words, left, base + 2, shade)
        }
        c.drawText(words, left, base, p)
        return width
    }

    fun rect(l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        fill.color = color
        c.drawRoundRect(l, t, r, b, radius, radius, fill)
    }

    fun dot(x: Float, y: Float, r: Float, color: Int) {
        fill.color = color
        c.drawCircle(x, y, r, fill)
    }

    fun path(p: Path, color: Int) {
        fill.color = color
        c.drawPath(p, fill)
    }

    fun outline(p: Path, width: Float, color: Int) {
        stroke.strokeWidth = width
        stroke.color = color
        c.drawPath(p, stroke)
    }

    fun line(x: Float, y: Float, x2: Float, y2: Float, width: Float, color: Int) {
        stroke.strokeWidth = width
        stroke.color = color
        c.drawLine(x, y, x2, y2, stroke)
    }

    /** A ring segment from the top, clockwise. [part] is 0 to 1. */
    fun ring(x: Float, y: Float, r: Float, width: Float, part: Float, color: Int) {
        stroke.strokeWidth = width
        stroke.color = color
        if (part >= 1f) c.drawCircle(x, y, r, stroke)
        else if (part > 0f) c.drawArc(x - r, y - r, x + r, y + r, -90f, 360 * part, false, stroke)
    }

    fun gradient(p: Path, a: Int, b: Int, alpha: Int = 255) {
        val r = RectF().also { p.computeBounds(it, true) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(r.left, r.top, r.left + r.width() * .5f, r.bottom, a, b, Shader.TileMode.CLAMP)
        paint.alpha = alpha
        c.drawPath(p, paint)
    }

    fun glow(p: Path, color: Int, radius: Float) = c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
    })

    // ---- glass ----

    /**
     * A piece of glass. Widgets can't blur the wallpaper, so the look comes from light alone:
     * a thick bright edge, a sharp glint on two corners, shade at the bottom and a drop shadow.
     */
    fun glass(p: Path, density: Float = 1f, edge: Float = 11f, shadow: Boolean = true, tint: Int = Color.WHITE) {
        val r = RectF().also { p.computeBounds(it, true) }
        fun white(a: Int) = Color.argb(a, 255, 255, 255)
        if (shadow) {
            c.save()
            c.clipOutPath(p)
            c.translate(0f, 8f)
            glow(p, Color.argb(95, 12, 4, 40), 16f)
            c.restore()
        }
        c.save()
        c.clipPath(p)
        path(p, Color.argb((34 * density).toInt().coerceAtMost(255), 24, 12, 64))
        val body = { a: Float -> Color.argb((a * density).toInt().coerceAtMost(255),
            Color.red(tint), Color.green(tint), Color.blue(tint)) }
        gradient(p, body(100f), body(36f))
        val soft = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        soft.color = white(165)
        soft.strokeWidth = edge
        soft.maskFilter = BlurMaskFilter(edge, BlurMaskFilter.Blur.NORMAL)
        c.drawPath(p, soft)
        c.translate(0f, -edge * .7f)
        soft.color = Color.argb(45, 30, 10, 80)
        soft.strokeWidth = edge * .7f
        soft.maskFilter = BlurMaskFilter(edge * .5f, BlurMaskFilter.Blur.NORMAL)
        c.drawPath(p, soft)
        c.restore()
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            shader = LinearGradient(r.left, r.top, r.right, r.bottom,
                intArrayOf(white(255), white(80), white(230)), null, Shader.TileMode.CLAMP)
        })
    }

    fun shine(l: Float, t: Float, r: Float, b: Float, blur: Float, alpha: Int = 160) =
        glow(Path().apply { addOval(l, t, r, b, Path.Direction.CW) }, Color.argb(alpha, 255, 255, 255), blur)

    fun sphere(x: Float, y: Float, r: Float, a: Int, b: Int) {
        val p = circle(x, y, r)
        glow(p, Color.argb(130, Color.red(a), Color.green(a), Color.blue(a)), r * .45f)
        gradient(p, a, b)
        c.save()
        c.clipPath(p)
        shine(x - r * .62f, y - r * .8f, x + r * .25f, y - r * .15f, r * .3f, 190)
        c.restore()
    }

    // ---- shapes ----

    fun circle(x: Float, y: Float, r: Float) = Path().apply { addCircle(x, y, r, Path.Direction.CW) }

    fun round(l: Float, t: Float, r: Float, b: Float, radius: Float) =
        Path().apply { addRoundRect(l, t, r, b, radius, radius, Path.Direction.CW) }

    fun scallop(x: Float, y: Float, r: Float, waves: Int = 12, depth: Float = .055f) = Path().apply {
        for (i in 0 until 360) {
            val t = Math.toRadians(i.toDouble())
            val d = r * (1 + depth * cos(waves * t))
            val px = (x + d * cos(t)).toFloat()
            val py = (y + d * sin(t)).toFloat()
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }

    /** About 42 x 29 at size 1. */
    fun cloud(x: Float, y: Float, size: Float) = Path().apply {
        fun at(v: Float, o: Float) = o + v * size
        addRoundRect(at(1f, x), at(14f, y), at(41f, x), at(29f, y), 7.5f * size, 7.5f * size, Path.Direction.CW)
        for ((cx, cy, r) in listOf(Triple(12f, 15f, 8f), Triple(23f, 11f, 11f), Triple(33f, 17f, 7.5f))) {
            op(circle(at(cx, x), at(cy, y), r * size), Path.Op.UNION)
        }
    }

    private fun moon(x: Float, y: Float, r: Float) = circle(x, y, r).apply {
        op(circle(x + r * .5f, y - r * .3f, r * .85f), Path.Op.DIFFERENCE)
    }

    // ---- weather icons, 46 x 44 at size 1 ----

    private fun drops(code: Int, color: Int) {
        when (code) {
            in 71..77, 85, 86 -> for (i in 0..2) dot(11f + i * 11, 38f + i % 2 * 5, 2.6f, color)
            in 95..99 -> path(Path().apply {
                moveTo(25f, 27f); lineTo(15f, 39f); lineTo(22f, 39f); lineTo(19f, 48f)
                lineTo(31f, 35f); lineTo(24f, 35f); close()
            }, color)
            else -> for (i in 0..2) line(13f + i * 11, 36f, 10f + i * 11, 44f, 3f, color)
        }
    }

    private fun fog(color: Int) {
        for (i in 0..3) line(4f + i % 2 * 6, 8f + i * 9, 36f + i % 2 * 6, 8f + i * 9, 3.5f, color)
    }

    private inline fun at(x: Float, y: Float, size: Float, draw: () -> Unit) {
        c.save()
        c.translate(x, y)
        c.scale(size, size)
        draw()
        c.restore()
    }

    /** Outlined clouds, as in the Minimal design. */
    fun lineIcon(x: Float, y: Float, code: Int, isDay: Boolean, white: Int, grey: Int) = at(x, y, 1f) {
        fun cloud(cx: Float, cy: Float, size: Float, color: Int) {
            val p = cloud(cx, cy, size)
            path(p, color)
            outline(p, 2.4f, white)
        }
        fun sun(cx: Float, cy: Float, r: Float) {
            dot(cx, cy, r, white)
            for (i in 0 until 8) {
                val a = Math.PI * i / 4
                val dx = cos(a).toFloat() * r
                val dy = sin(a).toFloat() * r
                line(cx + dx * 1.45f, cy + dy * 1.45f, cx + dx * 1.95f, cy + dy * 1.95f, r * .28f, white)
            }
        }
        when (code) {
            0 -> if (isDay) sun(23f, 22f, 10f) else path(moon(23f, 22f, 16f), white)
            1 -> {
                if (isDay) sun(31f, 14f, 7f) else path(moon(32f, 13f, 11f), white)
                cloud(0f, 13f, 1f, grey)
            }
            2, 3 -> {
                cloud(25f, -1f, .46f, white)
                cloud(0f, 5f, 1.08f, grey)
                cloud(4f, 26f, .62f, white)
            }
            45, 48 -> fog(white)
            else -> {
                cloud(1f, 0f, 1.05f, grey)
                drops(code, white)
            }
        }
    }

    /** Flat colours, for the other designs. */
    fun flatIcon(x: Float, y: Float, size: Float, code: Int, isDay: Boolean, cloud: Int, sun: Int) = at(x, y, size) {
        when (code) {
            0 -> if (isDay) dot(23f, 22f, 15f, sun) else path(moon(23f, 22f, 16f), sun)
            1, 2 -> {
                if (isDay) dot(33f, 13f, 12f, sun) else path(moon(33f, 13f, 12f), sun)
                path(cloud(0f, 11f, 1f), cloud)
            }
            3 -> path(cloud(1f, 6f, 1.05f), cloud)
            45, 48 -> fog(cloud)
            else -> {
                path(cloud(1f, 0f, 1.05f), cloud)
                drops(code, cloud)
            }
        }
    }
}

/** Maps design units to the widget's pixels: scaled to fit and centred. */
class Frame(width: Int, height: Int, designWidth: Float, designHeight: Float, margin: Float = 0f, stretch: Boolean = false) {
    val scale = min(width / (designWidth + 2 * margin), height / (designHeight + 2 * margin))

    /** Wide designs use all of the width. */
    val w = if (stretch) width / scale - 2 * margin else designWidth
    val h = designHeight
    val x = (width - w * scale) / 2
    val y = (height - h * scale) / 2

    fun apply(c: Canvas) {
        c.translate(x, y)
        c.scale(scale, scale)
    }
}
