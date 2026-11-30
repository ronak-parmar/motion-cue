package com.example.motioncues

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/**
 * Draws a ring of dots around the screen edges. The whole ring is shifted by
 * (offsetX, offsetY) pixels, driven by vehicle acceleration.
 */
class DotsView(context: Context) : View(context) {

    var offsetX = 0f
    var offsetY = 0f
    var dotRadiusPx = 12f
    var dotsPerEdge = 6
    var alphaPercent = 70

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edgeInset get() = dotRadiusPx * 3f

    override fun onDraw(canvas: Canvas) {
        paint.color = 0xFFFFFFFF.toInt()
        paint.alpha = (alphaPercent * 255 / 100).coerceIn(0, 255)

        val w = width.toFloat()
        val h = height.toFloat()
        val inset = edgeInset
        val n = dotsPerEdge

        // Left and right columns, plus top/bottom rows (corners shared).
        for (i in 0 until n) {
            val t = if (n == 1) 0.5f else i / (n - 1f)
            val y = inset + t * (h - 2 * inset)
            canvas.drawCircle(inset + offsetX, y + offsetY, dotRadiusPx, paint)
            canvas.drawCircle(w - inset + offsetX, y + offsetY, dotRadiusPx, paint)
        }
        val topBottomCount = (n * w / h).toInt().coerceAtLeast(3)
        for (i in 1 until topBottomCount - 1) {
            val t = i / (topBottomCount - 1f)
            val x = inset + t * (w - 2 * inset)
            canvas.drawCircle(x + offsetX, inset + offsetY, dotRadiusPx, paint)
            canvas.drawCircle(x + offsetX, h - inset + offsetY, dotRadiusPx, paint)
        }
    }
}
