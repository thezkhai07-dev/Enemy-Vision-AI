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
import java.io.File

class MainActivity : AppCompatActivity() {
    private var game = "Liên Quân Mobile"
    private lateinit var status: TextView
    private val requestCode = 4102
    private val videoPickerCode = 4103
    private val exportZipCode = 4104
    private val gameFolderPickerCode = 4105
    private val reportSaveCode = 4106
    private var pendingScanReport: String? = null
    private var waitingForOverlayPermission = false
    private var pendingZipFile: File? = null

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
        root.addView(text("Phân tích video trận đấu • Tạo dữ liệu huấn luyện AI"))

        root.addView(Button(this).apply {
            text = "Trò chơi: Liên Quân Mobile"
            setOnClickListener {
                game = if (game == "Liên Quân Mobile") "Free Fire" else "Liên Quân Mobile"
                text = "Trò chơi: $game"
            }
        })

        root.addView(Button(this).apply {
            text = "THÊM ẢNH & KHOANH VÙNG ĐỊCH"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, EnemyAnnotationActivity::class.java).putExtra("game", game))
            }
        })

        root.addView(Button(this).apply {
            text = "CHỌN VIDEO TRẬN ĐẤU"
            setOnClickListener { chooseGameplayVideo() }
        })

        root.addView(Button(this).apply {
            text = "CHỌN THƯ MỤC DATA GAME & QUÉT TÀI NGUYÊN"
            setOnClickListener { chooseGameDataFolder() }
        })

        root.addView(Button(this).apply {
            text = "CẤP QUYỀN & BẮT ĐẦU NHẬN DIỆN TRỰC TIẾP"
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
        root.addView(text("Quét Data game: chọn thư mục bằng bộ chọn Android. App chỉ liệt kê tệp có thể đọc, không sửa hoặc giải nén dữ liệu gốc. Android có thể chặn Android/data và Android/obb. Báo cáo CSV có thể xuất để kiểm tra tài nguyên." ))
        root.addView(text("Phân tích video: lấy 1 khung hình/giây, tối đa 900 ảnh. ZIP xuất ra gồm ảnh và mẫu CSV để gán nhãn nhân vật. Chức năng này không cần quyền chia sẻ màn hình."))
        root.addView(text("Nhận diện trực tiếp hiện vẫn dùng mô hình COCO person thử nghiệm, chưa được huấn luyện riêng cho Liên Quân."))
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun chooseGameDataFolder() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, gameFolderPickerCode)
    }

    private fun scanGameDataFolder(uri: Uri, grantedFlags: Int) {
        try {
            contentResolver.takePersistableUriPermission(
                uri, grantedFlags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            )
        } catch (_: Exception) { }
        status.text = "Đang quét thư mục game..."
        Thread {
            try {
                val result = GameDataScanner.scan(this, uri)
                val report = buildString {
                    appendLine("ENEMY VISION AI - GAME DATA SCAN")
                    appendLine("Files scanned: ${result.scanned}")
                    appendLine("Images: ${result.images}")
                    appendLine("Archives/game data: ${result.archives}")
                    appendLine("Models/binaries: ${result.models}")
                    appendLine("Other: ${result.other}")
                    appendLine("Inaccessible folders: ${result.inaccessible}")
                    appendLine("Note: file listing only; contents are not decoded or modified.")
                    appendLine()
                    append(result.csv)
                }
                runOnUiThread {
                    pendingScanReport = report
                    status.text = "Quét xong: ${result.scanned} tệp • ảnh ${result.images} • gói dữ liệu ${result.archives} • nhị phân ${result.models}. Chọn nơi lưu báo cáo."
                    val save = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "text/csv"
                        putExtra(Intent.EXTRA_TITLE, "EnemyVision-GameData-Inventory.csv")
                    }
                    startActivityForResult(save, reportSaveCode)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "Không quét được thư mục: ${e.message ?: e.javaClass.simpleName}"
                    Toast.makeText(this, status.text, Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun saveScanReport(uri: Uri) {
        val report = pendingScanReport ?: return
        Thread {
            try {
                contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(report) }
                    ?: throw IllegalStateException("Không mở được tệp báo cáo")
                pendingScanReport = null
                runOnUiThread { status.text = "Đã lưu báo cáo quét Data game (CSV)" }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Lỗi lưu báo cáo: ${e.message ?: e.javaClass.simpleName}" }
            }
        }.start()
    }

    private fun chooseGameplayVideo() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "video/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivityForResult(intent, videoPickerCode)
    }

    private fun processSelectedVideo(uri: Uri) {
        status.text = "Trạng thái: Đang trích xuất khung hình video..."
        Thread {
            val zip = File(cacheDir, "EnemyVision-${System.currentTimeMillis()}.zip")
            try {
                val count = VideoDatasetProcessor.createDataset(this, uri, zip) { progress ->
                    runOnUiThread {
                        status.text = "Đang xử lý video: $progress%"
                    }
                }
                runOnUiThread {
                    pendingZipFile = zip
                    status.text = "Đã trích xuất $count ảnh. Chọn nơi lưu tệp ZIP."
                    val export = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "application/zip"
                        putExtra(Intent.EXTRA_TITLE, "EnemyVision-${game.replace(" ", "-")}-dataset.zip")
                    }
                    startActivityForResult(export, exportZipCode)
                }
            } catch (e: Exception) {
                zip.delete()
                runOnUiThread {
                    status.text = "Không xử lý được video: ${e.message ?: e.javaClass.simpleName}"
                    Toast.makeText(this, status.text, Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun exportDataset(destination: Uri) {
        val source = pendingZipFile
        if (source == null || !source.exists()) {
            status.text = "Không tìm thấy gói dữ liệu tạm để xuất"
            return
        }
        Thread {
            try {
                contentResolver.openOutputStream(destination)?.use { output ->
                    source.inputStream().use { input -> input.copyTo(output) }
                } ?: throw IllegalStateException("Không mở được nơi lưu tệp")
                source.delete()
                pendingZipFile = null
                runOnUiThread {
                    status.text = "Đã xuất bộ dữ liệu ZIP thành công"
                    Toast.makeText(this, "Đã lưu bộ dữ liệu", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "Lỗi xuất ZIP: ${e.message ?: e.javaClass.simpleName}"
                }
            }
        }.start()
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

        if (request == gameFolderPickerCode) {
            if (result == Activity.RESULT_OK && data?.data != null) {
                scanGameDataFolder(data.data!!, data.flags)
            } else {
                status.text = "Đã hủy chọn thư mục Data game"
            }
            return
        }

        if (request == reportSaveCode) {
            if (result == Activity.RESULT_OK && data?.data != null) {
                saveScanReport(data.data!!)
            } else {
                status.text = "Đã hủy lưu báo cáo CSV"
            }
            return
        }

        if (request == videoPickerCode) {
            if (result == Activity.RESULT_OK && data?.data != null) {
                processSelectedVideo(data.data!!)
            } else {
                status.text = "Đã hủy chọn video"
            }
            return
        }

        if (request == exportZipCode) {
            if (result == Activity.RESULT_OK && data?.data != null) {
                exportDataset(data.data!!)
            } else {
                status.text = "Đã hủy lưu ZIP; gói tạm vẫn còn trong phiên app"
            }
            return
        }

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
            status.text = "Không khởi động được dịch vụ: ${e.message ?: e.javaClass.simpleName}"
            Toast.makeText(this, status.text, Toast.LENGTH_LONG).show()
        }
    }
}
