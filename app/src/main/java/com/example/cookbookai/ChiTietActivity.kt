package com.example.cookbookai

import android.app.Activity
import android.util.Log
import android.app.AlertDialog
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.ScrollView
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

/** Trang chi tiết của tất cả 36 món, dùng lại model MonAn đang có. */
class ChiTietActivity : CookBookActivity() {
    private val prefsNguyenLieu by lazy { DuLieuCaNhan.prefs(this, "cookbook_nguyenlieu") }
    private lateinit var mon: MonAn
    private lateinit var nutTim: TextView
    private val prefsAI by lazy { DuLieuCaNhan.prefs(this, "cookbook_goiy_ai") }
    private val aiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val hoiDapTheoNguyenLieu = mutableMapOf<String, NangCapGemini.HoiThoai>()

    private var boNgheDanhGia: ListenerRegistration? = null
    private var hienTatCa = false
    private data class NhanXetCongDong(
        val ten: String,
        val diem: Int,
        val noiDung: String,
        val thoiGian: Long
    )
    private var dsNhanXet = emptyList<NhanXetCongDong>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chi_tiet)

        // Firebase AI Logic yêu cầu App Check, kể cả khi thử trên máy ảo.
        // Không làm sập màn hình chi tiết nếu người dùng chưa cấu hình Firebase.
        try { AppCheckCauHinh.caiDat(this) } catch (_: Exception) { }

        MonAnCloud.batDau()
        mon = KhoMonAn.tim(intent.getStringExtra("ma_mon")) ?: run {
            Toast.makeText(this, "Món chưa tải được hoặc đã ẩn", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        DuLieuCaNhan.daXem(this, mon.ma)
        findViewById<View>(R.id.btnQuayLai).setOnClickListener { finish() }

        veMon()
        nutTim = findViewById(R.id.btnYeuThichChiTiet)
        capNhatTim()
        nutTim.setOnClickListener { doiYeuThich() }
        findViewById<CheckBox>(R.id.chkHoanThanhCongThuc).setOnClickListener { view ->
            val daNau = (view as CheckBox).isChecked
            DuLieuCaNhan.datHoanThanh(this, mon.ma, daNau)
            capNhatHoanThanh()
        }
        capNhatHoanThanh()

        hienThiNguyenLieu()
        hienThiGoiYDaLuu()
        findViewById<View>(R.id.btnGoiYThayThe).setOnClickListener { moGoiYThayThe() }
        findViewById<View>(R.id.btnBatDau).setOnClickListener {
            startActivity(Intent(this, NauAnActivity::class.java).putExtra("ma_mon", mon.ma))
        }

        findViewById<View>(R.id.btnVietDanhGiaCongDong).setOnClickListener {
            startActivity(Intent(this, DanhGiaActivity::class.java).putExtra("ma_mon", mon.ma))
        }
        findViewById<View>(R.id.btnXemTatCaDanhGia).setOnClickListener {
            hienTatCa = !hienTatCa
            veDanhGiaCongDong()
        }
    }

    override fun onResume() {
        super.onResume()
        if (!::mon.isInitialized) return
        MonAnCloud.dangKy(khiThongTinCapNhat)
        khiThongTinCapNhat()
        if (::nutTim.isInitialized) capNhatTim()
        capNhatHoanThanh()
    }

    override fun onStart() {
        super.onStart()
        if (!::mon.isInitialized) return
        boNgheDanhGia?.remove()
        findViewById<TextView>(R.id.txtTinhTrangDanhGia).text = "Đang tải đánh giá từ cộng đồng..."
        boNgheDanhGia = FirebaseFirestore.getInstance()
            .collection("danh_gia_cong_thuc")
            .document(mon.ma)
            .collection("nguoi_dung")
            .addSnapshotListener { ds, loi ->
                if (loi != null) {
                    findViewById<TextView>(R.id.txtTinhTrangDanhGia).text =
                        "Chưa tải được đánh giá: ${loi.localizedMessage ?: "Lỗi kết nối"}. Kiểm tra Firestore Rules và Internet."
                    return@addSnapshotListener
                }
                dsNhanXet = ds?.documents.orEmpty().mapNotNull { taiLieu ->
                    val diem = taiLieu.getLong("diem")?.toInt() ?: return@mapNotNull null
                    if (diem !in 1..5) return@mapNotNull null
                    NhanXetCongDong(
                        ten = taiLieu.getString("tenHienThi").orEmpty().ifBlank { "Người dùng CookBook" },
                        diem = diem,
                        noiDung = taiLieu.getString("nhanXet").orEmpty(),
                        thoiGian = taiLieu.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                    )
                }.sortedByDescending { it.thoiGian }
                veDanhGiaCongDong()
            }
    }

    override fun onStop() {
        boNgheDanhGia?.remove()
        boNgheDanhGia = null
        super.onStop()
    }

    private fun veDanhGiaCongDong() {
        val soLuot = dsNhanXet.size
        val trungBinh = if (soLuot == 0) 0.0 else dsNhanXet.map { it.diem }.average()
        findViewById<TextView>(R.id.txtDiemTrungBinh).text =
            if (soLuot == 0) "—" else String.format(Locale("vi", "VN"), "%.1f", trungBinh)
        findViewById<TextView>(R.id.txtSoLuotDanhGia).text = "$soLuot lượt đánh giá"
        findViewById<TextView>(R.id.txtSaoTrungBinh).text =
            if (soLuot == 0) "☆☆☆☆☆" else "★".repeat(trungBinh.toInt().coerceIn(0, 5)) +
                "☆".repeat(5 - trungBinh.toInt().coerceIn(0, 5))
        val tinhTrang = findViewById<TextView>(R.id.txtTinhTrangDanhGia)
        tinhTrang.text = if (soLuot == 0)
            "Chưa có đánh giá. Hãy là người đầu tiên chia sẻ trải nghiệm!"
        else "Nhận xét của những người đã đánh giá món này"

        val khung = findViewById<LinearLayout>(R.id.dsDanhGiaCongDong)
        khung.removeAllViews()
        val hienThi = if (hienTatCa) dsNhanXet else dsNhanXet.take(3)
        val mauChu = Color.parseColor("#49352B")
        hienThi.forEach { danhGia ->
            val the = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = khungMau("#FFFFFF", "#EEDFD5")
            }
            val dau = TextView(this).apply {
                text = "${danhGia.ten.take(50)}  ·  ${"★".repeat(danhGia.diem)}${"☆".repeat(5 - danhGia.diem)}"
                textSize = 13f
                setTextColor(mauChu)
                setTypeface(null, android.graphics.Typeface.BOLD)
            }
            the.addView(dau)
            val ngay = if (danhGia.thoiGian > 0L)
                SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale("vi", "VN")).format(Date(danhGia.thoiGian))
            else "Mới đăng"
            the.addView(TextView(this).apply {
                text = ngay
                textSize = 11f
                setTextColor(Color.parseColor("#987E70"))
                setPadding(0, dp(4), 0, dp(5))
            })
            the.addView(TextView(this).apply {
                text = danhGia.noiDung.ifBlank { "Đã đánh giá ${danhGia.diem}/5 sao (không có nhận xét)." }
                textSize = 13f
                setTextColor(mauChu)
                maxLines = if (hienTatCa) Int.MAX_VALUE else 5
            })
            khung.addView(the, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            })
        }
        findViewById<TextView>(R.id.btnXemTatCaDanhGia).apply {
            visibility = if (soLuot > 3) View.VISIBLE else View.GONE
            text = if (hienTatCa) "Thu gọn đánh giá  ↑" else "Xem tất cả $soLuot đánh giá  ↓"
        }
    }

    private fun capNhatTim() {
        val daThich = mon.ma in DuLieuCaNhan.yeuThich(this)
        nutTim.text = if (daThich) "♥" else "♡"
        nutTim.isSelected = daThich
        nutTim.contentDescription = if (daThich) "Bỏ yêu thích" else "Thêm vào yêu thích"
    }

    private fun doiYeuThich() {
        val daThich = DuLieuCaNhan.daoYeuThich(this, mon.ma)
        capNhatTim()
        Toast.makeText(this,
            if (daThich) "Đã thêm vào Yêu thích" else "Đã bỏ Yêu thích",
            Toast.LENGTH_SHORT).show()
    }

    private fun capNhatHoanThanh() {
        findViewById<CheckBox>(R.id.chkHoanThanhCongThuc).apply {
            isChecked = DuLieuCaNhan.daHoanThanh(this@ChiTietActivity, mon.ma)
            text = if (isChecked) "Đã hoàn thành" else "Đánh dấu đã hoàn thành"
        }
    }

    private fun hienThiNguyenLieu() {
        val khung = findViewById<LinearLayout>(R.id.danhSachNguyenLieu)
        val trangThai = findViewById<TextView>(R.id.trangThaiNguyenLieu)
        val phanTram = findViewById<TextView>(R.id.phanTramNguyenLieu)
        val thanh = findViewById<ProgressBar>(R.id.tienDoNguyenLieu)
        val luu = prefsNguyenLieu.getStringSet("nguyenlieu_${mon.ma}", emptySet()) ?: emptySet()
        val cacO = mutableListOf<CheckBox>()
        khung.removeAllViews()

        fun capNhat() {
            val daChon = cacO.count { it.isChecked }
            val tong = cacO.size
            val tile = if (tong == 0) 0 else 100 * daChon / tong
            trangThai.text = "Đã có $daChon/$tong nguyên liệu"
            phanTram.text = "$tile%"
            thanh.progress = tile
            val boChon = cacO.mapIndexedNotNull { index, o ->
                if (o.isChecked) index.toString() else null
            }.toSet()
            prefsNguyenLieu.edit().putStringSet("nguyenlieu_${mon.ma}", boChon).apply()
        }

        mon.nguyenLieu.forEachIndexed { index, nguyenLieu ->
            val o = CheckBox(this).apply {
                text = nguyenLieu
                textSize = 14f
                setTextColor(Color.parseColor("#49372D"))
                buttonTintList = ColorStateList.valueOf(Color.parseColor("#D65F3B"))
                minHeight = (42 * resources.displayMetrics.density).toInt()
                setPadding(2, 4, 0, 4)
                isChecked = index.toString() in luu
            }
            khung.addView(o)
            cacO.add(o)
            o.setOnCheckedChangeListener { _, _ -> capNhat() }
        }
        capNhat()
    }

    /** Chọn nguyên liệu chưa có rồi mở hộp thoại AI Gemini thật. */
    private fun moGoiYThayThe() {
        if (mon.nguyenLieu.isEmpty()) return
        val daCo = prefsNguyenLieu.getStringSet("nguyenlieu_${mon.ma}", emptySet()) ?: emptySet()
        val conThieu = mon.nguyenLieu.filterIndexed { i, _ -> i.toString() !in daCo }
        val ds = (if (conThieu.isNotEmpty()) conThieu else mon.nguyenLieu)
        AlertDialog.Builder(this)
            .setTitle("Bạn muốn thay nguyên liệu nào?")
            .setItems(ds.toTypedArray()) { _, viTri -> moHoiThoaiGemini(ds[viTri]) }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun dp(giaTri: Int): Int = (giaTri * resources.displayMetrics.density + .5f).toInt()

    private fun khungMau(mau: String, vien: String): GradientDrawable =
        GradientDrawable().apply {
            setColor(Color.parseColor(mau))
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.parseColor(vien))
        }

    override fun onPause() {
        MonAnCloud.huyDangKy(khiThongTinCapNhat)
        super.onPause()
    }

    private fun capNhatThoiGianVaDoKho() {
        if (!::mon.isInitialized) return
        val info = MonAnCloud.thongTin(mon)
        findViewById<TextView>(R.id.thongTinBuoc).text = "${mon.cacBuoc.size} bước · ${info.khauPhan} người"
        findViewById<TextView>(R.id.thoiGianChiTiet).text = "~${info.thoiGianPhut} phút"
        findViewById<TextView>(R.id.doKhoChiTiet).text = info.doKho
    }

    private fun veMon() {
        val anh = findViewById<ImageView>(R.id.anhChiTiet)
        AnhMonOnline.hienThi(anh, mon)
        // Bo góc ảnh trực tiếp; không cần thư viện ngoài.
        anh.clipToOutline = true

        findViewById<TextView>(R.id.nhanLoaiChiTiet).text = mon.loai.uppercase()
        findViewById<TextView>(R.id.tieuDeChiTiet).text = mon.ten
        findViewById<TextView>(R.id.moTaChiTiet).text = mon.moTa
        findViewById<TextView>(R.id.thongTinBuoc).text = "${mon.cacBuoc.size} bước"
        findViewById<TextView>(R.id.tenBuocDauTien).text =
            "Bước 1: ${mon.cacBuoc.firstOrNull()?.tieuDe ?: "Chuẩn bị"}"

        capNhatThoiGianVaDoKho()
    }

    private val khiThongTinCapNhat: () -> Unit = {
        val moi = KhoMonAn.tim(mon.ma)
        if (moi == null) finish()
        else if (moi != mon) {
            mon = moi
            veMon()
            hienThiNguyenLieu()
            hoiDapTheoNguyenLieu.clear()
        } else capNhatThoiGianVaDoKho()
    }

    private fun moHoiThoaiGemini(nguyenLieu: String) {
        val khung = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(12))
        }

        val moTa = TextView(this).apply {
            text = "🍳 ${mon.ten}\n🥕 Cần thay: $nguyenLieu"
            textSize = 14f
            setTextColor(Color.parseColor("#50382B"))
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = khungMau("#FFF3EA", "#F2DACB")
        }
        khung.addView(moTa)

        val cauHoi = EditText(this).apply {
            hint = "Ví dụ: Tôi có tôm, thay mực được không?"
            textSize = 14f
            minLines = 2
            maxLines = 3
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = khungMau("#FFFFFF", "#E6D8CF")
        }
        khung.addView(cauHoi, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        val thongBao = TextView(this).apply {
            text = "AI sẽ gợi ý lượng dùng, cách chế biến và những điều cần lưu ý. Bạn có thể để trống để AI tự đề xuất."
            textSize = 12f
            setTextColor(Color.parseColor("#89746A"))
        }
        khung.addView(thongBao, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        val dangTai = ProgressBar(this).apply { visibility = View.GONE }
        khung.addView(dangTai, LinearLayout.LayoutParams(dp(32), dp(32)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(10)
        })

        val cauTraLoi = TextView(this).apply {
            text = "Câu trả lời của Gemini sẽ xuất hiện tại đây."
            textSize = 14f
            setTextColor(Color.parseColor("#432F26"))
            setTextIsSelectable(true)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = khungMau("#FFF8F4", "#F0DFD5")
        }
        khung.addView(cauTraLoi, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        val nutLuu = Button(this).apply {
            text = "Lưu gợi ý này"
            isEnabled = false
            setAllCaps(false)
        }
        khung.addView(nutLuu, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

        val cuon = ScrollView(this).apply {
            addView(khung)
        }
        val hopThoai = AlertDialog.Builder(this)
            .setTitle("✦ Trợ lý thay thế nguyên liệu")
            .setView(cuon)
            .setPositiveButton("Hỏi Gemini", null)
            .setNegativeButton("Đóng", null)
            .create()

        var traLoiGanNhat = ""
        val lichSu = hoiDapTheoNguyenLieu.getOrPut(nguyenLieu) { NangCapGemini.HoiThoai() }
        var tacVuAI: Job? = null
        hopThoai.setOnDismissListener { tacVuAI?.cancel() }
        nutLuu.setOnClickListener {
            if (traLoiGanNhat.isNotBlank()) {
                prefsAI.edit().putString("goiy_${mon.ma}", "Cho $nguyenLieu:\n$traLoiGanNhat").apply()
                hienThiGoiYDaLuu()
                Toast.makeText(this, "Đã lưu gợi ý cho ${mon.ten}", Toast.LENGTH_SHORT).show()
            }
        }

        hopThoai.setOnShowListener {
            val nutHoi = hopThoai.getButton(AlertDialog.BUTTON_POSITIVE)
            nutHoi.setOnClickListener {
                val yeuCau = cauHoi.text.toString().trim()
                nutHoi.isEnabled = false
                nutLuu.isEnabled = false
                dangTai.visibility = View.VISIBLE
                thongBao.text = "Đang hỏi Gemini... Cần có Internet."
                tacVuAI = aiScope.launch {
                    try {
                        // Không gửi khóa API nào từ Android: SDK thông qua Firebase AI Logic.
                        if (FirebaseApp.getApps(this@ChiTietActivity).isEmpty()) {
                            throw IllegalStateException("Chưa kết nối Firebase. Hãy thêm app/google-services.json và Sync Gradle.")
                        }
                        val daChon = prefsNguyenLieu.getStringSet("nguyenlieu_${mon.ma}", emptySet()).orEmpty()
                        val ketQua = TroLyThayTheAI.hoi(mon, nguyenLieu, yeuCau, lichSu.noiDung(),
                            NangCapGemini.nguyenLieuDaChon(mon.nguyenLieu, daChon))
                        if (!hopThoai.isShowing) return@launch
                        traLoiGanNhat = ketQua
                        cauTraLoi.text = ketQua
                        lichSu.ghiNhan(yeuCau.ifBlank { "Gợi ý thay thế" }, ketQua)
                        thongBao.text = "Có thể nhập câu hỏi khác rồi bấm Hỏi Gemini để hỏi tiếp."
                        cauHoi.setText("")
                        cauHoi.hint = "Ví dụ: Tôi dị ứng hải sản, còn cách nào khác?"
                        nutLuu.isEnabled = true
                        cuon.post { cuon.fullScroll(View.FOCUS_DOWN) }
                    } catch (e: Exception) {
                        if (e is CancellationException && e !is TimeoutCancellationException) throw e
                        if (!hopThoai.isShowing) return@launch
                        // Ghi nguyên nhân gốc để phân biệt timeout, App Check, quota và lỗi API.
                        Log.e("CookBookGemini", "Trợ lý thay nguyên liệu thất bại", e)
                        cauTraLoi.text = LoiGemini.giaiThich(e)
                        thongBao.text = "Chưa nhận được câu trả lời. Xem Logcat: CookBookGemini."
                    } finally {
                        dangTai.visibility = View.GONE
                        nutHoi.isEnabled = true
                    }
                }
            }
        }
        hopThoai.show()
    }

    private fun hienThiGoiYDaLuu() {
        val ghiChu = prefsAI.getString("goiy_${mon.ma}", null)
        findViewById<TextView>(R.id.ghiChuGemini).apply {
            visibility = if (ghiChu.isNullOrBlank()) View.GONE else View.VISIBLE
            text = if (ghiChu.isNullOrBlank()) "" else "✦ Gợi ý đã lưu\n${NangCapGemini.lamSach(ghiChu.orEmpty())}"
        }
    }

    override fun onDestroy() {
        aiScope.cancel()
        super.onDestroy()
    }
}
