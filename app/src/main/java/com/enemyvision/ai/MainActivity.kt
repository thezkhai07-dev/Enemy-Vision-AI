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
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  val root = LinearLayout(this).apply { orientation=1; setPadding(28,40,28,28); setBackgroundColor(0xFF101820.toInt()) }
  fun text(s:String,size:Float=16f)=TextView(this).apply { text=s; textSize=size; setTextColor(-1); setPadding(0,12,0,12) }
  root.addView(text("ENEMY VISION AI",26f))
  root.addView(text("Phân tích hình ảnh màn hình • Không đọc bộ nhớ game"))
  root.addView(Button(this).apply { text="Trò chơi: Liên Quân Mobile"; setOnClickListener { game=if(game=="Liên Quân Mobile") "Free Fire" else "Liên Quân Mobile"; text="Trò chơi: "+game } })
  root.addView(Button(this).apply { text="CẤP QUYỀN & BẮT ĐẦU"; setOnClickListener { startCapture() } })
  root.addView(Button(this).apply { text="DỪNG NHẬN DIỆN"; setOnClickListener { stopService(Intent(this@MainActivity,CaptureService::class.java)); status.text="Đã dừng" } })
  status=text("Trạng thái: Chưa chạy"); root.addView(status)
  root.addView(text("Bản thử nghiệm nhận diện dáng người, chưa thể phân biệt chắc chắn địch với đồng đội. Cần dữ liệu và mô hình riêng cho từng game."))
  setContentView(root)
 }
 private fun startCapture() {
  if(!Settings.canDrawOverlays(this)) {
   startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+packageName)))
   Toast.makeText(this,"Bật quyền hiển thị trên ứng dụng khác rồi quay lại.",Toast.LENGTH_LONG).show(); return
  }
  val mgr=getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
  startActivityForResult(mgr.createScreenCaptureIntent(),requestCode)
 }
 @Deprecated("Compatibility")
 override fun onActivityResult(req:Int,result:Int,data:Intent?) {
  super.onActivityResult(req,result,data)
  if(req==requestCode && result==Activity.RESULT_OK && data!=null) {
   val svc=Intent(this,CaptureService::class.java).apply {
    putExtra(CaptureService.CODE,result); putExtra(CaptureService.DATA,data); putExtra(CaptureService.GAME,game)
   }
   ContextCompat.startForegroundService(this,svc); status.text="Đang phân tích màn hình"
  }
 }
}