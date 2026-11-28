package com.enemyvision.ai

import android.app.*
import android.content.Intent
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
    }

    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var overlay: TargetOverlay? = null
    private var wm: WindowManager? = null
    private var handler: Handler? = null
    private val busy = AtomicBoolean(false)

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopSelf()
        }
    }

    private val detector by lazy {
        PoseDetection.getClient(
            AccuratePoseDetectorOptions.Builder()
                .setDetectorMode(AccuratePoseDetectorOptions.STREAM_MODE)
                .build()
        )
    }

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

        startForeground(
            7,
            NotificationCompat.Builder(this, CHANNEL)
                .setContentTitle("Enemy Vision AI")
                .setContentText("Đang phân tích màn hình")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .build()
        )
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
            stopSelf()
            return START_NOT_STICKY
        }

        projection = (getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager)
            .getMediaProjection(code, data)
        projection?.registerCallback(projectionCallback, handler)
        begin()
        return START_NOT_STICKY
    }

    @Suppress("DEPRECATION")
    private fun begin() {
        val dm = DisplayMetrics()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        wm?.defaultDisplay?.getRealMetrics(dm)

        val width = dm.widthPixels
        val height = dm.heightPixels

        reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        reader?.setOnImageAvailableListener({ source ->
            val image = source.acquireLatestImage() ?: return@setOnImageAvailableListener
            if (!busy.compareAndSet(false, true)) {
                image.close()
                return@setOnImageAvailableListener
            }

            handler?.post {
                try {
                    analyze(image)
                } catch (_: Exception) {
                    image.close()
                    busy.set(false)
                }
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
        )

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
        val plane = image.planes[0]
        val pixelStride = plane.pixelStride
        val paddedWidth = image.width + (plane.rowStride - pixelStride * image.width) / pixelStride
        val paddedBitmap = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
        paddedBitmap.copyPixelsFromBuffer(plane.buffer)
        val bitmap = Bitmap.createBitmap(paddedBitmap, 0, 0, image.width, image.height)
        paddedBitmap.recycle()
        image.close()

        detector.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { pose ->
                val target = bounds(pose, image.width, image.height)
                val boxes = if (target != null) listOf(target) else emptyList()
                overlay?.post {
                    overlay?.targets = boxes
                    overlay?.invalidate()
                }
            }
            .addOnCompleteListener {
                bitmap.recycle()
                busy.set(false)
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
        detector.close()
        handler?.looper?.quitSafely()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
