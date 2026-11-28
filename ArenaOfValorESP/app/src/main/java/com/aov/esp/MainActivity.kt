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
            val count = data.clipData?.itemCount ?: if (data.data != null) 1 else 0
            Toast.makeText(this, "Đã chọn $count ảnh. Hãy gửi các ảnh đó trong cuộc trò chuyện để gán nhãn và huấn luyện.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized && Settings.canDrawOverlays(this)) {
            status.text = "Quyền overlay: đã cấp\nChia sẻ màn hình: chưa xác nhận\nModel AI: đang chờ bộ ảnh huấn luyện"
        }
    }
}
