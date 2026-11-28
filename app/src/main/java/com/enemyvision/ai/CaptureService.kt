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

class CaptureService:Service() {
 companion object { const val CODE="code"; const val DATA="data"; const val GAME="game"; const val CHANNEL="evai" }
 private var projection:MediaProjection?=null
 private var display:VirtualDisplay?=null
 private var reader:ImageReader?=null
 private var overlay:TargetOverlay?=null
 private var wm:WindowManager?=null
 private var handler:Handler?=null
 private val busy=AtomicBoolean(false)
 private val detector by lazy {
  PoseDetection.getClient(AccuratePoseDetectorOptions.Builder()
   .setDetectorMode(AccuratePoseDetectorOptions.STREAM_MODE).build())
 }
 override fun onCreate() {
  super.onCreate()
  val thread=HandlerThread("VisionWorker").apply { start() }; handler=Handler(thread.looper)
  if(Build.VERSION.SDK_INT>=26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL,"Enemy Vision",NotificationManager.IMPORTANCE_LOW))
  startForeground(7,NotificationCompat.Builder(this,CHANNEL).setContentTitle("Enemy Vision AI").setContentText("Đang phân tích màn hình").setSmallIcon(android.R.drawable.ic_menu_view).build())
 }
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
  val code=intent?.getIntExtra(CODE,0)?:0
  val data:Intent?=if(Build.VERSION.SDK_INT>=33) intent?.getParcelableExtra(DATA,Intent::class.java) else {
   @Suppress("DEPRECATION") intent?.getParcelableExtra(DATA)
  }
  if(data==null) { stopSelf(); return START_NOT_STICKY }
  projection=(getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager).getMediaProjection(code,data)
  begin(); return START_NOT_STICKY
 }
 @Suppress("DEPRECATION")
 private fun begin() {
  val dm=DisplayMetrics(); wm=getSystemService(WINDOW_SERVICE) as WindowManager; wm?.defaultDisplay?.getRealMetrics(dm)
  val w=dm.widthPixels; val h=dm.heightPixels
  reader=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2)
  reader?.setOnImageAvailableListener({ src ->
   val img=src.acquireLatestImage()?:return@setOnImageAvailableListener
   if(!busy.compareAndSet(false,true)) { img.close(); return@setOnImageAvailableListener }
   handler?.post { try { analyze(img) } finally { img.close(); busy.set(false) } }
  },handler)
  display=projection?.createVirtualDisplay("EnemyVision",w,h,dm.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader?.surface,null,handler)
  overlay=TargetOverlay(this)
  val p=WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT)
  p.gravity=Gravity.TOP or Gravity.START; wm?.addView(overlay,p)
 }
 private fun analyze(img:Image) {
  val plane=img.planes[0]; val stride=plane.pixelStride
  val padded=img.width+(plane.rowStride-stride*img.width)/stride
  val bmp=Bitmap.createBitmap(padded,img.height,Bitmap.Config.ARGB_8888); bmp.copyPixelsFromBuffer(plane.buffer)
  val crop=Bitmap.createBitmap(bmp,0,0,img.width,img.height); bmp.recycle()
  detector.process(InputImage.fromBitmap(crop,0)).addOnSuccessListener { poses ->
   val boxes=poses.mapNotNull { bounds(it,img.width,img.height) }
   overlay?.post { overlay?.targets=boxes; overlay?.invalidate() }
  }.addOnCompleteListener { crop.recycle() }
 }
 private fun bounds(pose:Pose,w:Int,h:Int):DetectedTarget? {
  val pts=pose.allPoseLandmarks.filter { it.inFrameLikelihood>0.45f }
  if(pts.size<5) return null
  val l=pts.minOf { it.position.x }.coerceIn(0f,w.toFloat())
  val r=pts.maxOf { it.position.x }.coerceIn(0f,w.toFloat())
  val t=pts.minOf { it.position.y }.coerceIn(0f,h.toFloat())
  val b=pts.maxOf { it.position.y }.coerceIn(0f,h.toFloat())
  if(r-l<24f || b-t<48f) return null
  return DetectedTarget(RectF(l,t,r,b))
 }
 override fun onDestroy() {
  display?.release(); reader?.close(); projection?.stop()
  overlay?.let { wm?.removeView(it) }; detector.close(); handler?.looper?.quitSafely()
  super.onDestroy()
 }
 override fun onBind(intent:Intent?):IBinder?=null
}