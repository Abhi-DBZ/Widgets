package com.abhidbz.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.abhidbz.widgets.weather.Weather
import com.abhidbz.widgets.weather.WeatherRenderer
import com.abhidbz.widgets.weather.WidgetSettings

/** Draws a widget on a piece of home screen, to show how much of the grid a size takes. */
object SizePreview {
    private const val ROWS = 3
    private val sample = Weather(21.1, 84, 14.5, 2, true, 75, 0)

    fun draw(context: Context, design: Design, size: WidgetSize, width: Int): Bitmap {
        val u = width / 360f // one dp on a typical phone
        val height = (ROWS * 96 * u + 16 * u).toInt()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
            Color.rgb(24, 32, 62), Color.rgb(104, 62, 92), Shader.TileMode.CLAMP)
        c.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), 24 * u, 24 * u, paint)
        paint.shader = null

        val margin = 8 * u
        val cellW = (width - 2 * margin) / size.columns
        val cellH = (height - 2 * margin) / ROWS
        val gap = 4 * u
        for (row in 0 until ROWS) for (col in 0 until size.columns) {
            paint.color = Color.argb(if (row < size.rows) 14 else 34, 255, 255, 255)
            val x = margin + col * cellW
            val y = margin + row * cellH
            c.drawRoundRect(x + gap, y + gap, x + cellW - gap, y + cellH - gap, 14 * u, 14 * u, paint)
        }

        val area = RectF(margin + gap, margin + gap,
            margin + size.columns * cellW - gap, margin + size.rows * cellH - gap)
        val result = WeatherRenderer(context).render(design, area.width().toInt(), area.height().toInt(),
            WidgetSettings(title = design.defaultTitle), sample, 61, 19)
        c.drawBitmap(result.bitmap, area.left, area.top, null)

        // On the home screen this line is a live TextClock
        val line = result.dateLine
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = line.typeface
            textSize = line.textSize
            color = if (design == Design.WEATHER) Color.rgb(222, 222, 222) else Color.WHITE
        }
        val words = if (design == Design.WEATHER) "Thu, 19.23 , Scattered Clouds" else "19:23"
        c.drawText(words, area.left + line.left, area.top + line.baseline, text)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * u
        paint.color = Color.argb(150, 255, 255, 255)
        c.drawRoundRect(area, 18 * u, 18 * u, paint)
        return bitmap
    }
}
