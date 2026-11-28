package com.aov.esp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.view.View

class EspOverlayView(context: Context) : View(context) {
    @Volatile private var statusText = "Đang khởi tạo…"
    private val panel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCC101827.toInt() }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize =  thirty()
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 70, 82) }

    private fun thirty() = 30f

    fun setStatus(value: String) {
        statusText = value
        postInvalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val lines = statusText.split('\n')
        val lineHeight = 38f
        val width = (lines.maxOfOrNull { text.measureText(it) } ?: 260f) + 36f
        val height = lines.size * lineHeight + 28f
        canvas.drawRoundRect(18f, 40f, 18f + width, 40f + height, 18f, 18f, panel)
        canvas.drawRoundRect(18f, 40f, 24f, 40f + height, 4f, 4f, accent)
        lines.forEachIndexed { index, line ->
            canvas.drawText(line, 38f, 72f + index * lineHeight, text)
        }
    }
}
