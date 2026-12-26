package com.abhidbz.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.text.format.DateFormat
import java.time.LocalDate
import java.util.Calendar
import java.util.GregorianCalendar
import kotlin.math.min

/** Draws a widget on a piece of home screen, to show how much of the grid a size takes. */
object SizePreview {
    private val time = GregorianCalendar(2026, Calendar.DECEMBER, 24, 19, 23, 48)

    val sample = Shared(
        "Lucknow", false, true,
        Weather(21.1, 84, 14.5, 2, true, 75, 24.0, 12.0,
            listOf(Hour(19, 21.0, 2), Hour(20, 20.0, 2), Hour(21, 19.0, 3), Hour(22, 18.0, 61), Hour(23, 17.0, 3), Hour(0, 16.0, 0)), 0),
        61, false, listOf(4200, 7300, 5700, 9400, 3100, 8300, 6482), 10_000, LocalDate.of(2026, 12, 24), 19,
    )

    fun options(spec: Spec) = WidgetOptions(spec, date = LocalDate.of(2027, 1, 1))

    fun draw(context: Context, slot: Slot, o: WidgetOptions, width: Int, rows: Int = slot.rows, shared: Shared = sample): Bitmap {
        val columns = maxOf(4, slot.columns)
        val u = width / 360f // one dp on a typical phone
        val margin = 8 * u
        val height = (rows * 96 * u + 2 * margin).toInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), wallpaper(o.spec.style), null,
            Shader.TileMode.CLAMP)
        c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 24 * u, 24 * u, paint)
        paint.shader = null

        val cellW = (width - 2 * margin) / columns
        val cellH = (height - 2 * margin) / rows
        val gap = 4 * u
        val from = (columns - slot.columns) / 2 // small widgets sit in the middle
        paint.color = Color.argb(30, 255, 255, 255)
        for (row in 0 until rows) for (col in 0 until columns) {
            if (row < slot.rows && col in from until from + slot.columns) continue
            val x = margin + col * cellW
            val y = margin + row * cellH
            c.drawRoundRect(x + gap, y + gap, x + cellW - gap, y + cellH - gap, 14 * u, 14 * u, paint)
        }
        val left = margin + from * cellW
        widget(context, c, RectF(left + gap, margin + gap,
            left + slot.columns * cellW - gap, margin + slot.rows * cellH - gap), o, shared)
        return bitmap
    }

    /** Draws the bitmap and, on top, what is live on the real home screen. */
    fun widget(context: Context, c: Canvas, area: RectF, o: WidgetOptions, shared: Shared) {
        val drawn = Painter(context).draw(area.width().toInt(), area.height().toInt(), o, shared)
        c.save()
        c.translate(area.left, area.top)
        c.drawBitmap(drawn.bitmap, 0f, 0f, null)
        for (t in drawn.live) {
            val p = t.paint()
            var words = DateFormat.format(t.pattern, time).toString()
            if (t.caps) words = words.uppercase()
            val x = if (t.center) (t.left + t.right - p.measureText(words)) / 2 else t.left
            c.drawText(words, x, t.baseline, p)
        }
        if (o.spec.kind == Kind.ANALOG) {
            val half = (min(area.width(), area.height()) / 2).toInt()
            c.translate(area.width() / 2, area.height() / 2)
            Painter.hands(o.spec.style).zip(listOf(221.9f, 142.8f, 288f)) { hand, angle ->
                c.save()
                c.rotate(angle)
                context.getDrawable(hand)!!.apply { setBounds(-half, -half, half, half) }.draw(c)
                c.restore()
            }
        }
        c.restore()
    }

    fun wallpaper(style: Style) = when (style) {
        Style.MINIMAL -> intArrayOf(Color.rgb(24, 32, 62), Color.rgb(104, 62, 92))
        Style.MATERIAL -> intArrayOf(Color.rgb(74, 66, 100), Color.rgb(48, 42, 68))
        Style.IOS -> intArrayOf(Color.rgb(110, 150, 205), Color.rgb(196, 172, 200))
        Style.GLASS -> intArrayOf(Color.rgb(98, 48, 190), Color.rgb(232, 74, 140), Color.rgb(255, 150, 90), Color.rgb(40, 110, 220))
    }
}
