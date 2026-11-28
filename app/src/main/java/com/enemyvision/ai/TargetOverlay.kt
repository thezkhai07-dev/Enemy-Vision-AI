package com.enemyvision.ai
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

data class DetectedTarget(val bounds:RectF)
class TargetOverlay(context:Context):View(context) {
 @Volatile var targets:List<DetectedTarget> = emptyList()
 private val box=Paint(3).apply { color=0xFFFF4D5A.toInt(); style=Paint.Style.STROKE; strokeWidth=5f }
 private val label=Paint(3).apply { color=-1; textSize=30f }
 override fun onDraw(c:Canvas) {
  super.onDraw(c)
  targets.forEachIndexed { i,t -> c.drawRoundRect(t.bounds,10f,10f,box); c.drawText("Muc tieu "+(i+1),t.bounds.left,(t.bounds.top-10).coerceAtLeast(30f),label) }
 }
}