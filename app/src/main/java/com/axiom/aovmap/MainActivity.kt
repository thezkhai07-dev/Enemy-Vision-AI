package com.axiom.aovmap

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.CountDownTimer
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {
    private val timers = mutableMapOf<String, CountDownTimer>()
    private val labels = mutableMapOf<String, TextView>()
    private lateinit var root: LinearLayout
    private lateinit var preview: TextView
    private val bg = Color.rgb(13, 19, 29)
    private val panel = Color.rgb(24, 34, 48)
    private val green = Color.rgb(25, 205, 132)
    private val white = Color.WHITE
    private val muted = Color.rgb(170, 184, 201)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(28))
            setBackgroundColor(bg)
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        })

        addText("AOV MAP ASSISTANT", 25f, green, true)
        addText("TACTICAL COMPANION  •  FAIR-PLAY TOOLS", 11f, muted, true)
        gap(18)
        section("TACTICAL ALERTS")
        addText("Nhắc nhở thủ công, không đọc trạng thái trận đấu.", 13f, muted)
        addSwitch("Nhắc mục tiêu lớn", true)
        addSwitch("Nhắc kiểm tra bụi cỏ", false)
        addSwitch("Nhắc phối hợp giao tranh", true)

        gap(14)
        section("JUNGLE TIMER")
        addText("Nhấn BẮT ĐẦU khi bạn xác nhận mục tiêu xuất hiện hoặc bị hạ.", 13f, muted)
        timerCard("Rồng", 120)
        timerCard("Tà thần", 240)
        timerCard("Bùa lợi", 90)

        gap(14)
        section("MINIMAP CUSTOMIZATION")
        addText("Bản xem trước trong ứng dụng, không phủ lên hoặc chỉnh sửa giao diện game.", 13f, muted)
        preview = TextView(this).apply {
            text = "◉ ĐỒNG ĐỘI                 MỤC TIÊU ◉\n\n       BẢN ĐỒ CHIẾN THUẬT\n\n◉ KHU VỰC RỪNG                 ĐƯỜNG"
            gravity = Gravity.CENTER
            textSize = 13f
            setTextColor(white)
            setPadding(dp(12), dp(22), dp(12), dp(22))
            setBackgroundColor(Color.rgb(35, 65, 58))
        }
        root.addView(preview, matchWidth())
        addText("Kích thước bản xem trước", 13f, muted)
        root.addView(SeekBar(this).apply {
            max = 100
            progress = 60
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    preview.textSize = 9f + value.coerceAtLeast(20) / 12f
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        })

        gap(14)
        section("TEAM NOTES")
        addText("Ghi chú nhanh để phối hợp với đồng đội.", 13f, muted)
        val notes = Button(this).apply {
            text = "MỞ GHI CHÚ CHIẾN THUẬT"
            setOnClickListener {
                val edit = EditText(this@MainActivity).apply {
                    hint = "Ví dụ: tập trung mục tiêu, chờ đồng đội..."
                    setTextColor(white)
                    setHintTextColor(muted)
                }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Ghi chú đội")
                    .setView(edit)
                    .setPositiveButton("LƯU") { _, _ -> toast("Đã lưu ghi chú trong phiên hiện tại.") }
                    .setNegativeButton("ĐÓNG", null)
                    .show()
            }
        }
        styleButton(notes)
        root.addView(notes, matchWidth())
        gap(18)
        addText("Ứng dụng không cung cấp tầm nhìn xuyên sương mù, không định vị đối thủ ẩn và không can thiệp tiến trình Liên Quân.", 12f, muted)
    }

    private fun timerCard(name: String, seconds: Int) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setBackgroundColor(panel)
        }
        card.addView(TextView(this).apply {
            text = name + "  •  " + seconds + "s"
            textSize = 16f
            setTextColor(white)
            setTypeface(null, Typeface.BOLD)
        })
        val time = TextView(this).apply {
            text = format(seconds * 1000L)
            textSize = 24f
            setTextColor(green)
            setPadding(0, dp(5), 0, dp(8))
        }
        labels[name] = time
        card.addView(time)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val start = Button(this).apply {
            text = "BẮT ĐẦU"
            setOnClickListener { startTimer(name, seconds) }
        }
        val reset = Button(this).apply {
            text = "ĐẶT LẠI"
            setOnClickListener {
                timers.remove(name)?.cancel()
                time.text = format(seconds * 1000L)
            }
        }
        row.addView(start, weighted())
        row.addView(reset, weighted())
        card.addView(row)
        root.addView(card, matchWidth())
        gap(8)
    }

    private fun startTimer(name: String, seconds: Int) {
        timers.remove(name)?.cancel()
        timers[name] = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(left: Long) { labels[name]?.text = format(left) }
            override fun onFinish() {
                labels[name]?.text = "ĐẾN GIỜ!"
                toast(name + ": hết giờ — hãy tự xác nhận trong trận.")
            }
        }.start()
    }

    private fun addSwitch(label: String, enabled: Boolean) {
        root.addView(Switch(this).apply {
            text = label
            isChecked = enabled
            setTextColor(white)
            textSize = 14f
            setPadding(0, dp(5), 0, dp(5))
            setOnCheckedChangeListener { _, checked ->
                toast(label + if (checked) ": đã bật" else ": đã tắt")
            }
        }, matchWidth())
    }

    private fun section(value: String) {
        addText(value, 16f, green, true).setPadding(0, dp(4), 0, dp(8))
    }

    private fun addText(value: String, size: Float, color: Int, bold: Boolean = false): TextView {
        val view = TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(3))
        }
        root.addView(view, matchWidth())
        return view
    }

    private fun gap(height: Int) {
        root.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun styleButton(button: Button) {
        button.setTextColor(white)
        button.setBackgroundColor(Color.rgb(28, 111, 84))
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun format(ms: Long): String {
        val total = (ms / 1000L).coerceAtLeast(0L)
        return String.format(Locale.US, "%02d:%02d", total / 60, total % 60)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun matchWidth() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun weighted() = LinearLayout.LayoutParams(
        0,
        LinearLayout.LayoutParams.WRAP_CONTENT,
        1f
    )

    override fun onDestroy() {
        timers.values.forEach { it.cancel() }
        timers.clear()
        super.onDestroy()
    }
}
