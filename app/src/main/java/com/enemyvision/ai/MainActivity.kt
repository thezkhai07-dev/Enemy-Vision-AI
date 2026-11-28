package com.enemyvision.ai

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private var game = "Liên Quân Mobile"
    private lateinit var status: TextView
    private val requestCode = 4102
    private var waitingForOverlayPermission = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = 1
            setPadding(28, 40, 28, 28)
            setBackgroundColor(0xFF101820.toInt())
        }

        fun text(s: String, size: Float = 16f) = TextView(this).apply {
            text = s
            textSize = size
            setTextColor(-1)
            setPadding(0, 12, 0, 12)
        }

        root.addView(text("ENEMY VISION AI", 26f))
        root.addView(text("Phân tích hình ảnh màn hình • Không đọc bộ nhớ game"))

        root.addView(Button(this).apply {
            text = "Trò chơi: Liên Quân Mobile"
            setOnClickListener {
                game = if (game == "Liên Quân Mobile") "Free Fire" else "Liên Quân Mobile"
                text = "Trò chơi: $game"
            }
        })

        root.addView(Button(this).apply {
            text = "CẤP QUYỀN & BẮT ĐẦU"
            setOnClickListener { requestPermissionsAndStart() }
        })

        root.addView(Button(this).apply {
            text = "DỪNG NHẬN DIỆN"
            setOnClickListener {
                stopService(Intent(this@MainActivity, CaptureService::class.java))
                status.text = "Trạng thái: Đã gửi yêu cầu dừng"
            }
        })

        status = text("Trạng thái: Chưa chạy")
        root.addView(status)
        root.addView(text("Bản thử nghiệm nhận diện dáng người, chưa thể phân biệt chắc chắn địch với đồng đội. Cần dữ liệu và mô hình riêng cho từng game."))
        setContentView(root)
    }

    private fun requestPermissionsAndStart() {
        if (!Settings.canDrawOverlays(this)) {
            waitingForOverlayPermission = true
            status.text = "Trạng thái: Đang chờ cấp quyền hiển thị nổi"
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
            Toast.makeText(
                this,
                "Bật quyền hiển thị trên ứng dụng khác, sau đó quay lại app.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        requestScreenCapture()
    }

    override fun onResume() {
        super.onResume()
        if (waitingForOverlayPermission) {
            waitingForOverlayPermission = false
            if (Settings.canDrawOverlays(this)) {
                status.text = "Trạng thái: Đã có quyền nổi, đang yêu cầu quyền chụp màn hình"
                requestScreenCapture()
            } else {
                status.text = "Trạng thái: Chưa được cấp quyền hiển thị nổi"
            }
        }
    }

    private fun requestScreenCapture() {
        try {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(manager.createScreenCaptureIntent(), requestCode)
        } catch (e: Exception) {
            status.text = "Không mở được quyền chụp màn hình: ${e.message ?: "Lỗi hệ thống"}"
            Toast.makeText(this, status.text, Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Compatibility")
    override fun onActivityResult(request: Int, result: Int, data: Intent?) {
        super.onActivityResult(request, result, data)
        if (request != requestCode) return

        if (result != Activity.RESULT_OK || data == null) {
            status.text = "Trạng thái: Bạn chưa cho phép chia sẻ màn hình"
            return
        }

        try {
            val serviceIntent = Intent(this, CaptureService::class.java).apply {
                putExtra(CaptureService.CODE, result)
                putExtra(CaptureService.DATA, data)
                putExtra(CaptureService.GAME, game)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
            status.text = "Trạng thái: Đã gửi yêu cầu khởi động nhận diện"
        } catch (e: Exception) {
            status.text = "Không khởi động được dịch vụ: ${e.message ?: "Lỗi hệ thống"}"
            Toast.makeText(this, status.text, Toast.LENGTH_LONG).show()
        }
    }
}
