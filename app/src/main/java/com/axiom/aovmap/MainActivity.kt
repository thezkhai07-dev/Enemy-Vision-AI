package com.axiom.aovmap

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val trackers = mutableListOf<EnemyTracker>()
    private val bg = Color.rgb(12, 18, 27)
    private val panel = Color.rgb(24, 34, 48)
    private val green = Color.rgb(31, 210, 139)
    private val white = Color.WHITE
    private val muted = Color.rgb(169, 184, 201)
    private val zones = listOf("Đường Tà thần", "Đường giữa", "Đường Rồng", "Sông", "Rừng phía Tà thần", "Rừng phía Rồng", "Gần trụ đồng minh", "Không xác định")
    private val routes = listOf("Chưa rõ hướng", "Về phía Tà thần", "Về phía Rồng", "Ra đường giữa", "Lùi về trụ địch", "Di chuyển trong rừng")

    private data class EnemyTracker(
        val number: Int,
        val hero: EditText,
        val zone: Spinner,
        val route: Spinner,
        val status: TextView,
        var lastSeenAt: Long? = null,
        var lastSeenZone: String = "",
        var lastRoute: String = ""
    )

    private val refresh = object : Runnable {
        override fun run() {
            trackers.forEach { updateStatus(it) }
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(28))
            setBackgroundColor(bg)
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        })

        text(root, "ENEMY VISION AI", 26f, green, true)
        text(root, "LAST-SEEN TRACKER  •  FAIR-PLAY ASSISTANT", 11f, muted, true)
        gap(root, 8)
        text(root, "Theo dõi thông tin bạn đã tự nhìn thấy và nhập vào. Ứng dụng KHÔNG đọc game, không nhìn xuyên sương mù và không biết vị trí hiện tại của địch.", 14f, white)
        gap(root, 14)
        section(root, "BẢN ĐỒ KHU VỰC")
        text(root, "Sơ đồ tham khảo để ghi nhớ khu vực cuối cùng phát hiện đối thủ:", 12f, muted)
        val map = TextView(this).apply {
            text = "          TÀ THẦN\n     [RỪNG TRÊN]\n\nĐƯỜNG TRÊN  ─────────\n          │       │\n       SÔNG ───────\n          │       │\nĐƯỜNG GIỮA ────────\n          │       │\n     [RỪNG DƯỚI]\nĐƯỜNG RỒNG ─────────\n             RỒNG"
            gravity = Gravity.CENTER
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.rgb(185, 230, 208))
            setPadding(dp(10), dp(14), dp(10), dp(14))
            setBackgroundColor(Color.rgb(27, 59, 52))
        }
        root.addView(map, matchWidth())
        gap(root, 14)
        section(root, "5 VỊ TRÍ CUỐI CÙNG ĐÃ THẤY")
        text(root, "Chọn tướng, khu vực và hướng di chuyển quan sát được. Bấm GHI NHẬN khi đối thủ vừa khuất tầm nhìn.", 12f, muted)

        for (i in 1..5) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(13), dp(12), dp(13), dp(12))
                setBackgroundColor(panel)
            }
            text(card, "ĐỐI THỦ " + i, 15f, green, true)
            val hero = EditText(this).apply {
                hint = "Tên tướng (ví dụ: Nakroth)"
                setSingleLine(true)
                textSize = 14f
                setTextColor(white)
                setHintTextColor(muted)
                setPadding(dp(8), dp(8), dp(8), dp(8))
            }
            card.addView(hero, matchWidth())
            text(card, "Khu vực cuối cùng nhìn thấy", 12f, muted)
            val zone = spinner(zones)
            card.addView(zone, matchWidth())
            text(card, "Hướng di chuyển quan sát được", 12f, muted)
            val route = spinner(routes)
            card.addView(route, matchWidth())
            val status = TextView(this).apply {
                text = "Chưa có dữ liệu — hãy tự ghi nhận khi nhìn thấy tướng địch."
                textSize = 12f
                setTextColor(white)
                setPadding(0, dp(9), 0, dp(9))
            }
            card.addView(status, matchWidth())
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val mark = Button(this).apply {
                text = "GHI NHẬN MẤT TẦM NHÌN"
                setOnClickListener {
                    val selectedHero = hero.text.toString().trim()
                    if (selectedHero.isEmpty()) {
                        Toast.makeText(this@MainActivity, "Nhập tên tướng trước nhé.", Toast.LENGTH_SHORT).show()
                    } else {
                        val item = trackers.first { it.number == i }
                        item.lastSeenAt = System.currentTimeMillis()
                        item.lastSeenZone = zone.selectedItem.toString()
                        item.lastRoute = route.selectedItem.toString()
                        updateStatus(item)
                        Toast.makeText(this@MainActivity, "Đã lưu vị trí cuối cùng nhìn thấy của " + selectedHero + ".", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            styleButton(mark)
            val clear = Button(this).apply {
                text = "XÓA"
                setOnClickListener {
                    val item = trackers.first { it.number == i }
                    item.lastSeenAt = null
                    item.status.text = "Đã xóa dữ liệu theo dõi."
                }
            }
            actions.addView(mark, LinearLayout.LayoutParams(0, dp(48), 1f))
            actions.addView(clear, LinearLayout.LayoutParams(dp(72), dp(48)))
            card.addView(actions)
            root.addView(card, matchWidth())
            gap(root, 10)
            trackers.add(EnemyTracker(i, hero, zone, route, status))
        }

        gap(root, 8)
        section(root, "CÁCH ĐỌC DỰ ĐOÁN")
        text(root, "• 0–10 giây: ưu tiên kiểm tra khu vực cuối cùng đã thấy.\n• 10–25 giây: đối thủ có thể đã đổi hướng hoặc vào bụi/rừng.\n• Trên 25 giây: thông tin cũ, không nên coi là vị trí hiện tại.\n\nHướng đi chỉ là ghi chú từ quan sát của bạn; ứng dụng không tự suy ra tọa độ thật.", 13f, white)
        gap(root, 12)
        text(root, "CÔNG CỤ HỖ TRỢ CHIẾN THUẬT HỢP LỆ — không overlay lên game, không đọc bộ nhớ, không hook/inject, không chặn gói tin.", 11f, muted)
    }

    private fun updateStatus(item: EnemyTracker) {
        val seen = item.lastSeenAt ?: return
        val elapsed = ((System.currentTimeMillis() - seen) / 1000L).coerceAtLeast(0L)
        val heroName = item.hero.text.toString().trim().ifEmpty { "Tướng địch" }
        val age = if (elapsed < 60) elapsed.toString() + " giây" else (elapsed / 60).toString() + " phút " + (elapsed % 60) + " giây"
        val confidence = when {
            elapsed <= 10 -> "MỚI — kiểm tra khu vực cuối cùng"
            elapsed <= 25 -> "ĐANG CŨ ĐI — có thể đã đổi hướng"
            else -> "CŨ — không đáng tin như vị trí hiện tại"
        }
        item.status.text = heroName + " • Lần cuối thấy: " + item.lastSeenZone +
            "\nĐã mất tầm nhìn: " + age + "\nGhi chú hướng: " + item.lastRoute + "\n" + confidence
        item.status.setTextColor(if (elapsed <= 10) green else if (elapsed <= 25) Color.YELLOW else Color.LTGRAY)
    }

    private fun spinner(values: List<String>): Spinner {
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, values).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        return Spinner(this).apply { this.adapter = adapter }
    }

    private fun section(root: LinearLayout, value: String) {
        text(root, value, 16f, green, true)
    }

    private fun text(root: LinearLayout, value: String, size: Float, color: Int, bold: Boolean = false) {
        root.addView(TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(5))
        }, matchWidth())
    }

    private fun gap(root: LinearLayout, height: Int) {
        root.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun styleButton(button: Button) {
        button.textSize = 11f
        button.setTextColor(white)
        button.setBackgroundColor(Color.rgb(27, 112, 83))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun matchWidth() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(refresh)
        handler.post(refresh)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
