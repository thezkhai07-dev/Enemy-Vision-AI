package com.enemyvision.ai

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.accurate.AccuratePoseDetectorOptions
import java.util.concurrent.atomic.AtomicBoolean

class CaptureService : Service() {
    companion object {
        const val CODE = "code"
        const val DATA = "data"
        const val GAME = "game"
        const val CHANNEL = "evai"
        private const val NOTIFICATION_ID = 7
    }

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var overlay: TargetOverlay? = null
    private var wm: WindowManager? = null
    private var handler: Handler? = null
    private val busy = AtomicBoolean(false)
    private val firstFrame = AtomicBoolean(false)

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            updateNotification("Chia sẻ màn hình đã dừng")
            stopSelf()
        }
    }

    private val detectorLazy = lazy {
        PoseDetection.getClient(
            AccuratePoseDetectorOptions.Builder()
                .setDetectorMode(AccuratePoseDetectorOptions.STREAM_MODE)
                .build()
        )
    }
    private val detector by detectorLazy

    override fun onCreate() {
        super.onCreate()
        val thread = HandlerThread("VisionWorker").apply { start() }
        handler = Handler(thread.looper)

        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(
                    NotificationChannel(CHANNEL, "Enemy Vision", NotificationManager.IMPORTANCE_LOW)
                )
        }

        val notification = buildNotification("Đang khởi tạo chia sẻ màn hình")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(message: String) =
        NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("Enemy Vision AI")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()

    private fun updateNotification(message: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(message))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val code = intent?.getIntExtra(CODE, 0) ?: 0
        val data: Intent? = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(DATA)
        }

        if (data == null) {
            updateNotification("Thiếu dữ liệu cấp quyền chia sẻ màn hình")
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            projection = (getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager)
                .getMediaProjection(code, data)
                ?: throw IllegalStateException("Android không cấp MediaProjection")

            projection?.registerCallback(projectionCallback, handler)
            begin()
            updateNotification("Đã bật chia sẻ màn hình, đang chờ khung hình đầu tiên")
        } catch (e: Exception) {
            updateNotification("Không lấy được màn hình: ${e.message ?: e.javaClass.simpleName}")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    @Suppress("DEPRECATION")
    private fun begin() {
        val dm = DisplayMetrics()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        wm?.defaultDisplay?.getRealMetrics(dm)

        val width = dm.widthPixels
        val height = dm.heightPixels
        require(width > 0 && height > 0) { "Kích thước màn hình không hợp lệ" }

        reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)
        reader?.setOnImageAvailableListener({ source ->
            val image = try {
                source.acquireLatestImage()
            } catch (_: Exception) {
                null
            } ?: return@setOnImageAvailableListener

            if (!busy.compareAndSet(false, true)) {
                image.close()
                return@setOnImageAvailableListener
            }

            if (firstFrame.compareAndSet(false, true)) {
                updateNotification("Đã nhận khung hình màn hình • Đang phân tích")
            }

            handler?.post {
                try {
                    analyze(image)
                } catch (e: Exception) {
                    try { image.close() } catch (_: Exception) {}
                    busy.set(false)
                    updateNotification("Lỗi phân tích hình ảnh: ${e.message ?: e.javaClass.simpleName}")
                }
            } ?: run {
                image.close()
                busy.set(false)
            }
        }, handler)

        display = projection?.createVirtualDisplay(
            "EnemyVision",
            width,
            height,
            dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader?.surface,
            null,
            handler
        ) ?: throw IllegalStateException("Không tạo được luồng hình ảnh màn hình")

        overlay = TargetOverlay(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        wm?.addView(overlay, params)
    }

    private fun analyze(image: Image) {
        // Save dimensions before closing Image; callbacks must not access a closed Image.
        val imageWidth = image.width
        val imageHeight = image.height
        val plane = image.planes[0]
        val pixelStride = plane.pixelStride
        val paddedWidth = imageWidth + (plane.rowStride - pixelStride * imageWidth) / pixelStride
        val paddedBitmap = Bitmap.createBitmap(paddedWidth, imageHeight, Bitmap.Config.ARGB_8888)
        paddedBitmap.copyPixelsFromBuffer(plane.buffer)
        val bitmap = Bitmap.createBitmap(paddedBitmap, 0, 0, imageWidth, imageHeight)
        paddedBitmap.recycle()
        image.close()

        try {
            detector.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { pose ->
                    val target = bounds(pose, imageWidth, imageHeight)
                    val boxes = if (target != null) listOf(target) else emptyList()
                    overlay?.post {
                        overlay?.targets = boxes
                        overlay?.invalidate()
                    }
                }
                .addOnFailureListener { error ->
                    updateNotification("Lỗi AI: ${error.localizedMessage ?: "không phân tích được ảnh"}")
                }
                .addOnCompleteListener {
                    bitmap.recycle()
                    busy.set(false)
                }
        } catch (e: Exception) {
            bitmap.recycle()
            busy.set(false)
            updateNotification("Không chạy được bộ nhận diện: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    private fun bounds(pose: Pose, width: Int, height: Int): DetectedTarget? {
        val points = pose.allPoseLandmarks.filter { it.inFrameLikelihood > 0.45f }
        if (points.size < 5) return null

        val left = points.minOf { it.position.x }.coerceIn(0f, width.toFloat())
        val right = points.maxOf { it.position.x }.coerceIn(0f, width.toFloat())
        val top = points.minOf { it.position.y }.coerceIn(0f, height.toFloat())
        val bottom = points.maxOf { it.position.y }.coerceIn(0f, height.toFloat())

        if (right - left < 24f || bottom - top < 48f) return null
        return DetectedTarget(RectF(left, top, right, bottom))
    }

    override fun onDestroy() {
        display?.release()
        reader?.close()
        projection?.unregisterCallback(projectionCallback)
        projection?.stop()
        overlay?.let { wm?.removeView(it) }
        if (detectorLazy.isInitialized()) {
            try { detector.close() } catch (_: Exception) {}
        }
        handler?.looper?.quitSafely()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
