package com.enemyvision.ai

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

data class DetectedTarget(val bounds: RectF)

class TargetOverlay(context: Context) : View(context) {
    @Volatile
    var targets: List<DetectedTarget> = emptyList()
        set(value) {
            field = value
            postInvalidate()
        }

    private val density = resources.displayMetrics.density
    private fun dp(value: Float) = value * density

    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(255, 65, 75)
        style = Paint.Style.STROKE
        strokeWidth = dp(3f)
    }
    private val labelBackground = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(220, 35, 48)
        style = Paint.Style.FILL
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(12f)
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
    }
    private val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xD91A202B.toInt()
        style = Paint.Style.FILL
    }
    private val panelTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = dp(15f)
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
    }
    private val panelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFE5EDF7.toInt()
        textSize = dp(12f)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(50, 220, 105)
        style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val snapshot = targets
        snapshot.forEachIndexed { index, target ->
            val bounds = RectF(target.bounds)
            if (bounds.width() <= 1f || bounds.height() <= 1f) return@forEachIndexed

            canvas.drawRoundRect(bounds, dp(7f), dp(7f), boxPaint)

            val label = "NHÂN VẬT ${index + 1}"
            val textWidth = labelPaint.measureText(label)
            val labelHeight = dp(23f)
            val labelRect = RectF(
                bounds.left,
                (bounds.top - labelHeight).coerceAtLeast(dp(2f)),
                bounds.left + textWidth + dp(18f),
                (bounds.top - labelHeight).coerceAtLeast(dp(2f)) + labelHeight
            )
            canvas.drawRoundRect(labelRect, dp(5f), dp(5f), labelBackground)
            canvas.drawText(label, labelRect.left + dp(9f), labelRect.bottom - dp(6f), labelPaint)
        }

        drawStatusPanel(canvas, snapshot.size)
    }

    private fun drawStatusPanel(canvas: Canvas, count: Int) {
        val left = dp(14f)
        val top = dp(14f)
        val width = dp(190f)
        val height = dp(76f)
        val panel = RectF(left, top, left + width, top + height)

        canvas.drawRoundRect(panel, dp(13f), dp(13f), panelPaint)
        canvas.drawCircle(left + dp(17f), top + dp(20f), dp(5f), dotPaint)
        canvas.drawText("ENEMY VISION AI", left + dp(30f), top + dp(25f), panelTitlePaint)
        canvas.drawText("Đang nhận diện nhân vật...", left + dp(13f), top + dp(48f), panelTextPaint)
        canvas.drawText("Phát hiện: $count nhân vật", left + dp(13f), top + dp(66f), panelTextPaint)
    }
}
