package com.aov.esp

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File

class MainActivity : Activity() {
    private lateinit var status: TextView
    private val projectionRequest = 4102

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 32, 24, 24)
            setBackgroundColor(Color.rgb(10, 16, 27))
        }
        root.addView(TextView(this).apply {
            text = "AOV REALTIME ESP"
            textSize = 25f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "LIÊN QUÂN MOBILE • AI VISION"
            textSize = 13f
            setTextColor(Color.rgb(255, 75, 85))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 26)
        })
        status = TextView(this).apply {
            text = "Trạng thái: chưa chia sẻ màn hình\nModel AI: chưa được huấn luyện/tích hợp"
            textSize = 15f
            setTextColor(Color.rgb(220, 230, 245))
            setPadding(14, 18, 14, 18)
            setBackgroundColor(Color.rgb(24, 35, 52))
        }
        root.addView(status)
        root.addView(makeButton("1. CẤP QUYỀN HIỂN THỊ NỔI") { requestOverlayPermission() })
        root.addView(makeButton("2. BẮT ĐẦU CHIA SẺ MÀN HÌNH") { requestCapture() })
        root.addView(makeButton("DỪNG ESP / CHIA SẺ") {
            stopService(Intent(this, CaptureService::class.java).setAction(CaptureService.ACTION_STOP))
            status.text = "Đã gửi lệnh dừng chia sẻ màn hình."
        })
        root.addView(makeButton("CHỌN ẢNH TƯỚNG ĐỊCH ĐỂ GỬI") { chooseTrainingImages() })
        root.addView(TextView(this).apply {
            text = "Giai đoạn hiện tại: dựng đường truyền hình ảnh thời gian thực và overlay. AI sẽ chỉ đánh dấu địch sau khi có ảnh bạn cung cấp, được gán nhãn và huấn luyện thành model riêng. App không giả lập kết quả nhận diện."
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(4, 24, 4, 4)
        })
        setContentView(root)
    }

    private fun makeButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(0, 12, 0, 0)
        layoutParams = lp
    }

    private fun requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Đã có quyền hiển thị nổi", Toast.LENGTH_SHORT).show()
        } else {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
    }

    private fun requestCapture() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Hãy cấp quyền hiển thị nổi trước", Toast.LENGTH_LONG).show()
            requestOverlayPermission()
            return
        }
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), projectionRequest)
    }

    private fun chooseTrainingImages() {
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(pick, 4103)
    }

    @Deprecated("Compatibility with Android activity result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == projectionRequest) {
            if (resultCode == RESULT_OK && data != null) {
                val service = Intent(this, CaptureService::class.java).apply {
                    putExtra(CaptureService.EXTRA_RESULT_CODE, resultCode)
                    putExtra(CaptureService.EXTRA_RESULT_DATA, data)
                }
                androidx.core.content.ContextCompat.startForegroundService(this, service)
                status.text = "Đã yêu cầu chia sẻ màn hình. Đang khởi tạo bộ thu hình…\nModel AI: chưa có model Liên Quân."
            } else {
                status.text = "Bạn đã từ chối chia sẻ màn hình."
            }
        } else if (requestCode == 4103 && resultCode == RESULT_OK && data != null) {
            importTrainingImages(data)
        }
    }

    private fun importTrainingImages(data: Intent) {
        val uris = mutableListOf<Uri>()
        data.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
        } ?: data.data?.let { uris.add(it) }

        if (uris.isEmpty()) {
            Toast.makeText(this, "Không có ảnh được chọn", Toast.LENGTH_SHORT).show()
            return
        }

        Thread {
            var saved = 0
            val folder = File(filesDir, "training/inbox").apply { mkdirs() }
            uris.forEachIndexed { index, uri ->
                try {
                    val ext = when (contentResolver.getType(uri)) {
                        "image/png" -> "png"
                        "image/webp" -> "webp"
                        else -> "jpg"
                    }
                    val output = File(folder, "aov_sample_${System.currentTimeMillis()}_${index}.$ext")
                    contentResolver.openInputStream(uri)?.use { input ->
                        output.outputStream().use { out -> input.copyTo(out) }
                    } ?: throw IllegalStateException("Không đọc được ảnh")
                    if (output.length() > 0L) saved++ else output.delete()
                } catch (_: Exception) { }
            }
            runOnUiThread {
                Toast.makeText(
                    this,
                    "Đã nhập $saved/${uris.size} ảnh vào bộ dữ liệu mẫu trong ứng dụng.",
                    Toast.LENGTH_LONG
                ).show()
                status.text = "Ảnh huấn luyện đã lưu: $saved\nThư mục nội bộ: training/inbox\nModel AI: chờ gán nhãn và huấn luyện."
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && Settings.canDrawOverlays(this)) {
            status.text = "Quyền overlay: đã cấp\nChia sẻ màn hình: chưa xác nhận\nModel AI: đang chờ bộ ảnh huấn luyện"
        }
    }
}
