package com.enemyvision.ai

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min

class EnemyAnnotationActivity : AppCompatActivity() {
    private lateinit var canvasView: AnnotationCanvas
    private lateinit var info: TextView
    private var game: String = "Liên Quân Mobile"
    private var pendingZip: File? = null

    companion object {
        private const val PICK_IMAGE = 7201
        private const val SAVE_ZIP = 7202
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        game = intent.getStringExtra("game") ?: "Liên Quân Mobile"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 12, 12, 12)
            setBackgroundColor(Color.rgb(13, 20, 30))
        }
        info = TextView(this).apply {
            text = "GAME: $game\nChọn ảnh, sau đó kéo ngón tay quanh từng tướng địch."
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(8, 8, 8, 12)
        }
        root.addView(info)

        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(actionButton("CHỌN ẢNH") { chooseImage() }, weightParams())
        row1.addView(actionButton("HOÀN TÁC") { canvasView.undo() ; refreshInfo() }, weightParams())
        row1.addView(actionButton("XÓA KHUNG") { canvasView.clearBoxes(); refreshInfo() }, weightParams())
        root.addView(row1)

        canvasView = AnnotationCanvas()
        root.addView(canvasView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(actionButton("LƯU ẢNH + NHÃN") { saveAnnotation() }, weightParams())
        row2.addView(actionButton("XUẤT DATASET") { exportDataset() }, weightParams())
        root.addView(row2)

        root.addView(TextView(this).apply {
            text = "Mỗi khung đỏ là một địch. Có thể khoanh nhiều địch trong một ảnh. Nhãn được lưu theo định dạng YOLO (class 0 = enemy)."
            setTextColor(0xFFB9C7D8.toInt())
            textSize = 12f
            setPadding(8, 8, 8, 4)
        })
        setContentView(root)
    }

    private fun weightParams() = LinearLayout.LayoutParams(0, 52, 1f).apply {
        setMargins(3, 3, 3, 3)
    }

    private fun actionButton(label: String, action: () -> Unit) =
        Button(this).apply {
            text = label
            textSize = 11f
            setOnClickListener { action() }
        }

    private fun chooseImage() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, PICK_IMAGE)
    }

    @Deprecated("Compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PICK_IMAGE) {
            if (resultCode != Activity.RESULT_OK || data?.data == null) return
            val uri = data.data!!
            try {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri, data.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) { }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
                val bitmap = contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, options)
                } ?: throw IllegalStateException("Không đọc được ảnh")
                canvasView.setBitmap(bitmap)
                refreshInfo()
            } catch (e: Exception) {
                Toast.makeText(this, "Không mở được ảnh: ${e.message}", Toast.LENGTH_LONG).show()
            }
            return
        }
        if (requestCode == SAVE_ZIP) {
            if (resultCode == Activity.RESULT_OK && data?.data != null) {
                val source = pendingZip
                if (source == null || !source.exists()) {
                    Toast.makeText(this, "Không tìm thấy ZIP tạm", Toast.LENGTH_LONG).show()
                    return
                }
                Thread {
                    try {
                        contentResolver.openOutputStream(data.data!!)?.use { output ->
                            source.inputStream().use { input -> input.copyTo(output) }
                        } ?: throw IllegalStateException("Không mở được nơi lưu")
                        source.delete()
                        pendingZip = null
                        runOnUiThread {
                            Toast.makeText(this, "Đã xuất dataset thành công", Toast.LENGTH_LONG).show()
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            Toast.makeText(this, "Lỗi xuất ZIP: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }.start()
            }
        }
    }

    private fun refreshInfo() {
        info.text = "GAME: $game\nSố vùng địch đã khoanh: ${canvasView.boxes.size}"
    }

    private fun saveAnnotation() {
        val bitmap = canvasView.currentBitmap
        val boxes = canvasView.boxes
        if (bitmap == null) {
            Toast.makeText(this, "Hãy chọn ảnh trước", Toast.LENGTH_SHORT).show()
            return
        }
        if (boxes.isEmpty()) {
            Toast.makeText(this, "Hãy kéo khoanh ít nhất một vùng địch", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val slug = if (game.contains("Free", true)) "free-fire" else "lien-quan"
            val base = File(filesDir, "enemy_dataset/$slug")
            val images = File(base, "images")
            val labels = File(base, "labels")
            images.mkdirs()
            labels.mkdirs()
            val id = "enemy_${System.currentTimeMillis()}"
            FileOutputStream(File(images, "$id.jpg")).use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 94, it)
            }
            val labelText = boxes.joinToString(separator = "\n") { box ->
                val cx = ((box.centerX() / bitmap.width).coerceIn(0f, 1f))
                val cy = ((box.centerY() / bitmap.height).coerceIn(0f, 1f))
                val w = ((box.width() / bitmap.width).coerceIn(0f, 1f))
                val h = ((box.height() / bitmap.height).coerceIn(0f, 1f))
                "0 ${"%.6f".format(java.util.Locale.US, cx)} ${"%.6f".format(java.util.Locale.US, cy)} ${"%.6f".format(java.util.Locale.US, w)} ${"%.6f".format(java.util.Locale.US, h)}"
            }
            File(labels, "$id.txt").writeText(labelText + "\n")
            File(base, "classes.txt").writeText("enemy\n")
            canvasView.clearBoxes()
            refreshInfo()
            Toast.makeText(this, "Đã lưu ảnh và ${boxes.size} nhãn địch", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Lỗi lưu nhãn: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun exportDataset() {
        val root = File(filesDir, "enemy_dataset")
        val files = root.walkTopDown().filter { it.isFile }.toList()
        if (files.isEmpty()) {
            Toast.makeText(this, "Chưa có ảnh nào được gán nhãn", Toast.LENGTH_LONG).show()
            return
        }
        Thread {
            try {
                val zip = File(cacheDir, "EnemyVision-annotated-${System.currentTimeMillis()}.zip")
                ZipOutputStream(FileOutputStream(zip)).use { out ->
                    files.forEach { file ->
                        val relative = file.relativeTo(root).invariantSeparatorsPath
                        out.putNextEntry(ZipEntry(relative))
                        file.inputStream().use { it.copyTo(out) }
                        out.closeEntry()
                    }
                }
                runOnUiThread {
                    pendingZip = zip
                    val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "application/zip"
                        putExtra(Intent.EXTRA_TITLE, "EnemyVision-annotated-dataset.zip")
                    }
                    startActivityForResult(intent, SAVE_ZIP)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Không tạo được dataset: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private inner class AnnotationCanvas : View(this@EnemyAnnotationActivity) {
        var currentBitmap: Bitmap? = null
            private set
        val boxes = mutableListOf<RectF>()
        private var activeBox: RectF? = null
        private val imageRect = RectF()
        private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 55, 65)
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x33FF3344
            style = Paint.Style.FILL
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }

        fun setBitmap(bitmap: Bitmap) {
            currentBitmap?.takeIf { it !== bitmap }?.recycle()
            currentBitmap = bitmap
            boxes.clear()
            activeBox = null
            invalidate()
        }

        fun undo() {
            if (boxes.isNotEmpty()) boxes.removeAt(boxes.lastIndex)
            invalidate()
        }

        fun clearBoxes() {
            boxes.clear()
            activeBox = null
            invalidate()
        }

        private fun updateImageRect() {
            val bitmap = currentBitmap ?: return
            val scale = min(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
            val w = bitmap.width * scale
            val h = bitmap.height * scale
            val left = (width - w) / 2f
            val top = (height - h) / 2f
            imageRect.set(left, top, left + w, top + h)
        }

        private fun toBitmapPoint(x: Float, y: Float): Pair<Float, Float>? {
            val bitmap = currentBitmap ?: return null
            if (!imageRect.contains(x, y)) return null
            val bx = ((x - imageRect.left) / imageRect.width()) * bitmap.width
            val by = ((y - imageRect.top) / imageRect.height()) * bitmap.height
            return bx.coerceIn(0f, bitmap.width.toFloat()) to by.coerceIn(0f, bitmap.height.toFloat())
        }

        private fun toViewRect(box: RectF): RectF {
            val bitmap = currentBitmap ?: return RectF()
            val sx = imageRect.width() / bitmap.width
            val sy = imageRect.height() / bitmap.height
            return RectF(
                imageRect.left + box.left * sx,
                imageRect.top + box.top * sy,
                imageRect.left + box.right * sx,
                imageRect.top + box.bottom * sy
            )
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(Color.rgb(5, 9, 15))
            val bitmap = currentBitmap
            if (bitmap == null) {
                canvas.drawText("Chọn ảnh để bắt đầu khoanh vùng", 24f, height / 2f, textPaint)
                return
            }
            updateImageRect()
            canvas.drawBitmap(bitmap, null, imageRect, imagePaint)
            boxes.forEachIndexed { index, box ->
                val rect = toViewRect(box)
                canvas.drawRect(rect, fillPaint)
                canvas.drawRect(rect, boxPaint)
                canvas.drawText("ĐỊCH ${index + 1}", rect.left + 5f, (rect.top - 8f).coerceAtLeast(30f), textPaint)
            }
            activeBox?.let {
                val rect = toViewRect(it)
                canvas.drawRect(rect, fillPaint)
                canvas.drawRect(rect, boxPaint)
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val point = toBitmapPoint(event.x, event.y) ?: return false
                    activeBox = RectF(point.first, point.second, point.first, point.second)
                    parent?.requestDisallowInterceptTouchEvent(true)
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val point = toBitmapPoint(event.x, event.y) ?: run {
                        val bitmap = currentBitmap ?: return true
                        val x = ((event.x - imageRect.left) / imageRect.width()) * bitmap.width
                        val y = ((event.y - imageRect.top) / imageRect.height()) * bitmap.height
                        x.coerceIn(0f, bitmap.width.toFloat()) to y.coerceIn(0f, bitmap.height.toFloat())
                    }
                    activeBox?.right = point.first
                    activeBox?.bottom = point.second
                    activeBox?.let {
                        val l = min(it.left, it.right)
                        val r = max(it.left, it.right)
                        val t = min(it.top, it.bottom)
                        val b = max(it.top, it.bottom)
                        it.set(l, t, r, b)
                    }
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    activeBox?.let {
                        val normalized = RectF(
                            min(it.left, it.right), min(it.top, it.bottom),
                            max(it.left, it.right), max(it.top, it.bottom)
                        )
                        if (normalized.width() >= 12f && normalized.height() >= 12f) boxes.add(normalized)
                    }
                    activeBox = null
                    parent?.requestDisallowInterceptTouchEvent(false)
                    invalidate()
                    refreshInfo()
                    return true
                }
            }
            return true
        }
    }
}
