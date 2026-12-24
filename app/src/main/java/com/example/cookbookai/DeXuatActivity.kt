package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Button
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/** Gợi ý món theo nguyên liệu + chat Gemini nhiều lượt. Không cần thay XML. */
class DeXuatActivity : CookBookActivity() {
    private lateinit var nhap: EditText
    private lateinit var danhSach: LinearLayout
    private lateinit var soKetQua: TextView
    private lateinit var aiTraLoi: TextView
    private lateinit var khungBienTau: View
    private lateinit var tenBienTau: TextView
    private lateinit var moTaBienTau: TextView

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var ketQua = emptyList<GoiYMonPhuHop.KetQua>()
    private var goiYBienTau: GoiYMonBienTau.GoiY? = null
    private var daTim = false
    private var nguyenLieuDaTim = ""

    private data class TinNhan(val nguoiDung: Boolean, val noiDung: String)
    private val lichSuChat = mutableListOf<TinNhan>()
    private var nguyenLieuCuaChat = ""
    private var phienAI: PhienAI? = null

    // Mỗi PhienAI chứa một phiên chat thật; Firebase tự giữ lịch sử các lượt thành công.
    private class PhienAI(val tenModel: String) {
        val chat = Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = tenModel,
                generationConfig = generationConfig { maxOutputTokens = 1800 }
            ).startChat()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_de_xuat)
        try { AppCheckCauHinh.caiDat(this) } catch (_: Exception) { }

        findViewById<View>(R.id.btnQuayLaiBep).setOnClickListener { finish() }
        nhap = findViewById(R.id.edtNguyenLieuDeXuat)
        danhSach = findViewById(R.id.danhSachDeXuat)
        soKetQua = findViewById(R.id.txtSoGoiY)
        aiTraLoi = findViewById(R.id.txtKetQuaGemini)
        khungBienTau = findViewById(R.id.khungGoiYBienTau)
        tenBienTau = findViewById(R.id.txtTenMonBienTau)
        moTaBienTau = findViewById(R.id.txtMoTaMonBienTau)

        findViewById<Button>(R.id.btnTimMonPhuHop).setOnClickListener { timMon() }
        findViewById<Button>(R.id.btnHoiGeminiDeXuat).apply {
            text = "✦ Trò chuyện với đầu bếp Gemini"
            setOnClickListener { moTroChuyen() }
        }
        findViewById<View>(R.id.btnCachNauBienTau).setOnClickListener {
            val mon = goiYBienTau ?: return@setOnClickListener
            AlertDialog.Builder(this)
                .setTitle("Cách nấu gợi ý: ${mon.tenMon}")
                .setMessage("${mon.cachNau}\n\n${mon.luuY}\n\nBạn có thể hỏi Gemini chi tiết hơn về món này.")
                .setNegativeButton("Đóng", null)
                .setPositiveButton("Hỏi Gemini") { _, _ ->
                    moTroChuyen("Hướng dẫn chi tiết cách nấu ${mon.tenMon} với nguyên liệu tôi có. Cho biết định lượng, thời gian và các bước cụ thể.")
                }.show()
        }
        aiTraLoi.text = "Bấm ‘Trò chuyện với đầu bếp Gemini’ để hỏi nhiều câu liên tiếp, kể cả món chưa có trong app."
        hienThiMon()
    }

    private fun timMon(): Boolean {
        val nguyenLieu = nhap.text.toString().trim()
        if (GoiYMonPhuHop.tachNguyenLieu(nguyenLieu).isEmpty()) {
            ketQua = emptyList()
            goiYBienTau = null
            khungBienTau.visibility = View.GONE
            daTim = false
            nguyenLieuDaTim = ""
            datLaiChat()
            hienThiMon()
            aiTraLoi.text = "Nhập nguyên liệu hợp lệ để nhận gợi ý mới."
            nhap.error = "Nhập nguyên liệu, ngăn cách bằng dấu phẩy"
            nhap.requestFocus()
            return false
        }
        ketQua = GoiYMonPhuHop.tim(nguyenLieu)
        goiYBienTau = GoiYMonBienTau.tuNguyenLieu(nguyenLieu)
        khungBienTau.visibility = if (goiYBienTau == null) View.GONE else View.VISIBLE
        goiYBienTau?.let {
            tenBienTau.text = it.tenMon
            moTaBienTau.text = "${it.giaiThich}\n${it.luuY}"
        }
        if (nguyenLieuDaTim != nguyenLieu) datLaiChat()
        nguyenLieuDaTim = nguyenLieu
        daTim = true
        hienThiMon()
        aiTraLoi.text = if (ketQua.isEmpty())
            "Chưa có công thức sát nguyên liệu trong kho. Bạn có thể hỏi Gemini cách nấu một món mới."
        else "Đã lọc ${ketQua.size} công thức gần đúng. Hỏi Gemini để được tư vấn thêm hoặc hướng dẫn nấu món mới."
        return true
    }

    private fun hienThiMon() {
        danhSach.removeAllViews()
        soKetQua.text = if (daTim) "Công thức có sẵn gần đúng (${ketQua.size} món)" else "Gợi ý từ công thức"
        if (ketQua.isEmpty()) {
            danhSach.addView(TextView(this).apply {
                text = if (!daTim) "Nhập nguyên liệu rồi bấm Tìm món phù hợp."
                    else "Không có món đủ liên quan trong kho. Bạn vẫn có thể hỏi Gemini cách chế biến."
                textSize = 13f
                setTextColor(Color.parseColor("#917C70"))
                setPadding(dp(12), dp(14), dp(12), dp(20))
            })
            return
        }
        ketQua.forEach { ket ->
            val mon = ket.mon
            val item = LayoutInflater.from(this)
                .inflate(R.layout.item_mon_ca_nhan, danhSach, false)
            item.findViewById<ImageView>(R.id.anhCaNhan).setImageResource(mon.anh)
            item.findViewById<TextView>(R.id.nhanLoaiCaNhan).text = mon.loai.uppercase()
            item.findViewById<TextView>(R.id.tenMonCaNhan).text = mon.ten
            item.findViewById<TextView>(R.id.thongTinCaNhan).text =
                "Khớp ${ket.soTrung}/${ket.soNhap} nguyên liệu · ${mon.cacBuoc.size} bước" +
                    (if (ket.ghiChu.startsWith("Có thể điều chỉnh")) "\nCần điều chỉnh loại cá" else "")
            item.contentDescription = "${mon.ten}. ${ket.ghiChu}"
            val tim = item.findViewById<TextView>(R.id.btnTimCaNhan)
            fun capNhatTim() {
                tim.text = if (mon.ma in DuLieuCaNhan.yeuThich(this)) "♥" else "♡"
            }
            capNhatTim()
            tim.setOnClickListener {
                DuLieuCaNhan.daoYeuThich(this, mon.ma)
                capNhatTim()
            }
            item.setOnClickListener {
                startActivity(Intent(this, ChiTietActivity::class.java)
                    .putExtra("ma_mon", mon.ma))
            }
            danhSach.addView(item)
        }
    }

    private fun datLaiChat() {
        phienAI = null
        lichSuChat.clear()
        nguyenLieuCuaChat = ""
    }

    private fun taoNguCanh(): String {
        val nguyenLieu = nhap.text.toString().trim().ifBlank { "Người dùng chưa liệt kê nguyên liệu." }
        val monTrongApp = ketQua.take(8).joinToString("; ") { "${it.mon.ten} (${it.mon.loai})" }
            .ifBlank { "Không có công thức gần đúng trong kho." }
        val monBienTau = goiYBienTau?.let { "${it.tenMon}: ${it.giaiThich}" }
            ?: "Chưa có món biến tấu offline."
        return """
            Bạn là đầu bếp AI thân thiện của ứng dụng CookBook AI, nói tiếng Việt rõ ràng.
            Nguyên liệu hiện tại: $nguyenLieu.
            Các kết quả đã lọc từ kho app theo nguyên liệu: $monTrongApp.
            Danh sách này không phải toàn bộ kho. Khi tư vấn món ăn kèm, ưu tiên món bổ sung hợp vị, không phải món chính khác không liên quan.
            Nếu không có bằng chứng món tồn tại trong app, gọi đó là gợi ý AI, không khẳng định có sẵn.
            Gợi ý biến tấu CHƯA lưu vào app: $monBienTau.
            Có thể trò chuyện nhiều lượt: nhớ món đang thảo luận, nguyên liệu, khẩu phần,
            các thay thế được nói ở các lượt trước.
            Nếu người dùng hỏi món CHƯA có trong app, vẫn hướng dẫn được: tên món,
            nguyên liệu và lượng tham khảo, sơ chế, từng bước, mức lửa, thời gian,
            cách kiểm tra thực phẩm chín an toàn và các nguyên liệu còn thiếu.
            Nêu rõ đó là công thức AI gợi ý, KHÔNG nói đã có trong app.
            Không khẳng định đã có gia vị nếu người dùng chưa nói; nêu các thứ cần bổ sung.
            Trả lời đúng câu đang hỏi. Hỏi ngắn đáp ngắn; công thức đầy đủ thì nêu định lượng, khẩu phần, trình tự, thời gian và mức lửa. Nếu người dùng đổi khẩu phần, tính lại lượng dựa trên công thức vừa nói.
        """.trimIndent()
    }

    // Khi đổi model hoặc kết nối lại, đưa các lượt trước vào prompt để không mất ngữ cảnh.
    private fun promptKhoiTao(cauHoi: String): String {
        val cu = lichSuChat.dropLast(1).takeLast(16).joinToString("\n") {
            (if (it.nguoiDung) "Khách: " else "Đầu bếp: ") + it.noiDung.take(1800)
        }
        return NangCapGemini.taoPrompt(taoNguCanh() + "\n\nKhách hỏi: $cauHoi",
            NangCapGemini.CheDo.TU_VAN, lichSu = cu)
    }

    private suspend fun guiGeminiNhieuLuot(cauHoi: String): String {
        val taoMoi = phienAI == null
        if (taoMoi) phienAI = PhienAI("gemini-3.5-flash-lite")
        val prompt = if (taoMoi) promptKhoiTao(cauHoi) else
            "$cauHoi\n(Trả lời tự nhiên, giữ ngữ cảnh trước, không dùng ký hiệu Markdown.)"
        try {
            return withTimeout(30_000L) {
                NangCapGemini.phanHoiThat(phienAI!!.chat.sendMessage(prompt).text.orEmpty())
            }
        } catch (e: Exception) {
            if (e is CancellationException && e !is TimeoutCancellationException) throw e
            val quaTai = NangCapGemini.coTheThuLai(e)
            if (!quaTai || phienAI?.tenModel == "gemini-3.8-flash") throw e
            // Model du phong: khoi tao chat moi va mang theo hoi thoai cu.
            phienAI = PhienAI("gemini-3.8-flash")
            return withTimeout(30_000L) {
                NangCapGemini.phanHoiThat(phienAI!!.chat.sendMessage(promptKhoiTao(cauHoi)).text.orEmpty())
            }
        }
    }

    private fun dp(n: Int): Int = (n * resources.displayMetrics.density).toInt()

    private fun nen(mau: String, vien: String? = null): GradientDrawable = GradientDrawable().apply {
        setColor(Color.parseColor(mau))
        cornerRadius = dp(16).toFloat()
        if (vien != null) setStroke(dp(1), Color.parseColor(vien))
    }

    private fun chu(noiDung: String, coChu: Float, mau: String, dam: Boolean = false) = TextView(this).apply {
        text = noiDung
        textSize = coChu
        setTextColor(Color.parseColor(mau))
        if (dam) setTypeface(null, Typeface.BOLD)
    }

    private fun moTroChuyen(cauHoiSan: String? = null) {
        val nguyenLieu = nhap.text.toString().trim()
        if (nguyenLieu != nguyenLieuCuaChat && lichSuChat.isNotEmpty()) datLaiChat()
        if (nguyenLieu.isNotBlank() && (nguyenLieuDaTim != nguyenLieu || !daTim)) {
            timMon() // Cập nhật món phù hợp trước khi đưa ngữ cảnh cho Gemini.
        }
        nguyenLieuCuaChat = nguyenLieu

        val khung = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(14), dp(13), dp(12))
            setBackgroundColor(Color.parseColor("#FFF9F5"))
        }
        val tieuDe = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tieuDe.addView(chu("✦ Đầu bếp Gemini", 18f, "#9E412C", true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val nutMoi = chu("Chat mới", 13f, "#B54F31", true).apply {
            setPadding(dp(8), dp(8), dp(5), dp(8))
        }
        tieuDe.addView(nutMoi)
        khung.addView(tieuDe)
        khung.addView(chu("Hỏi tiếp nhiều lần • Công thức ngoài kho cũng được", 12f, "#88766B"))

        val cuon = ScrollView(this).apply {
            clipToPadding = false
            setPadding(0, dp(9), 0, dp(9))
        }
        val tinNhan = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        cuon.addView(tinNhan)
        khung.addView(cuon, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val hangNhap = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM }
        val oChat = EditText(this).apply {
            hint = "Ví dụ: Nấu bao lâu? Thay gia vị gì?"
            textSize = 13f
            minLines = 1
            maxLines = 3
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = nen("#FFFFFF", "#EAD7CB")
        }
        hangNhap.addView(oChat, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val gui = chu("Gửi", 14f, "#FFFFFF", true).apply {
            gravity = Gravity.CENTER
            background = nen("#C85434")
            setPadding(dp(13), dp(11), dp(13), dp(11))
        }
        hangNhap.addView(gui, LinearLayout.LayoutParams(dp(65), dp(49)).apply { leftMargin = dp(7) })
        khung.addView(hangNhap)

        val dialog = AlertDialog.Builder(this)
            .setView(khung)
            .setNegativeButton("Đóng", null)
            .create()

        fun hienTin(nguoiDung: Boolean, noiDung: String) {
            val bong = chu(if (nguoiDung) noiDung else NangCapGemini.lamSach(noiDung), 14f, if (nguoiDung) "#FFFFFF" else "#48382F").apply {
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = if (nguoiDung) nen("#BF553B") else nen("#FFFFFF", "#EADFD7")
                setTextIsSelectable(true)
            }
            val bo = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = if (nguoiDung) Gravity.END else Gravity.START
            }
            bo.addView(bong, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT))
            tinNhan.addView(bo, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(10) })
            cuon.post { cuon.fullScroll(View.FOCUS_DOWN) }
        }

        if (lichSuChat.isEmpty()) {
            hienTin(false, "Chào bạn! Bạn có thể hỏi món muốn nấu, cách chế biến, thời gian, thay nguyên liệu hoặc hỏi tiếp câu trước. Mình sẽ dựa trên nguyên liệu bạn đã nhập nếu có.")
        } else lichSuChat.forEach { hienTin(it.nguoiDung, it.noiDung) }

        var tacVuChat: Job? = null
        dialog.setOnDismissListener {
            if (tacVuChat?.isActive == true) {
                tacVuChat?.cancel()
                phienAI = null
                // Không giữ câu hỏi chưa nhận được câu trả lời khi đóng hộp thoại.
                if (lichSuChat.lastOrNull()?.nguoiDung == true) lichSuChat.removeAt(lichSuChat.lastIndex)
            }
        }
        nutMoi.setOnClickListener {
            datLaiChat()
            nguyenLieuCuaChat = nhap.text.toString().trim()
            tinNhan.removeAllViews()
            hienTin(false, "Đã bắt đầu cuộc trò chuyện mới. Bạn muốn nấu món gì?")
        }

        gui.setOnClickListener {
            val hoi = oChat.text.toString().trim()
            if (hoi.isEmpty() || !gui.isEnabled) return@setOnClickListener
            oChat.text.clear()
            lichSuChat.add(TinNhan(true, hoi))
            hienTin(true, hoi)
            gui.isEnabled = false
            nutMoi.isEnabled = false
            nutMoi.alpha = 0.5f
            gui.alpha = 0.5f
            val dangTraLoi = chu("Gemini đang trả lời...", 12f, "#917C70")
            tinNhan.addView(dangTraLoi)
            cuon.post { cuon.fullScroll(View.FOCUS_DOWN) }

            tacVuChat = scope.launch {
                try {
                    // Chat thật: ghi nhớ lượt trước; quá tải sẽ thử model dự phòng.
                    val traLoi = guiGeminiNhieuLuot(hoi)
                    if (!dialog.isShowing) return@launch
                    tinNhan.removeView(dangTraLoi)
                    lichSuChat.add(TinNhan(false, traLoi))
                    hienTin(false, traLoi)
                } catch (e: Exception) {
                    tinNhan.removeView(dangTraLoi)
                    if (e is CancellationException && e !is TimeoutCancellationException) throw e
                    if (!dialog.isShowing) return@launch
                    // Không đưa lượt hỏi thất bại vào phiên mới; để người dùng gửi lại ngay.
                    phienAI = null
                    if (lichSuChat.lastOrNull()?.nguoiDung == true) lichSuChat.removeAt(lichSuChat.lastIndex)
                    if (oChat.text.isBlank()) oChat.setText(hoi)
                    hienTin(false, LoiGemini.giaiThich(e))
                    // Không lưu câu trả lời lỗi thành lịch sử hội thoại AI.
                    // Nếu gửi lại câu hỏi cũ, chat mới sẽ có ngữ cảnh nguyên liệu ban đầu.
                } finally {
                    gui.isEnabled = true
                    gui.alpha = 1f
                    nutMoi.isEnabled = true
                    nutMoi.alpha = 1f
                }
            }
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.94f).toInt(),
            (resources.displayMetrics.heightPixels * 0.76f).toInt()
        )
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (!cauHoiSan.isNullOrBlank()) oChat.setText(cauHoiSan)
    }

    override fun onResume() {
        super.onResume()
        if (::danhSach.isInitialized && ketQua.isNotEmpty()) hienThiMon()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
