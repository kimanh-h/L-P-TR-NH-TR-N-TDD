package com.example.cookbookai

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class MainActivity : CookBookActivity() {

    private lateinit var danhSachView: LinearLayout
    private lateinit var nhomTheLoai: LinearLayout
    private lateinit var nhomCham: LinearLayout
    private lateinit var oTimKiem: EditText
    private lateinit var thongBao: TextView
    private lateinit var tieuDeDanhSach: TextView
    private lateinit var cuonTrangChu: ScrollView
    private lateinit var anhNoiBat: ImageView
    private lateinit var tenNoiBat: TextView
    private lateinit var thongTinNoiBat: TextView
    private lateinit var thoiGianNoiBat: TextView
    private lateinit var nutTim: TextView
    private lateinit var menuBen: LinearLayout
    private lateinit var nenCheMenu: View
    private lateinit var menuNoiDung: LinearLayout

    private val luu by lazy { DuLieuCaNhan.prefs(this) }
    private var theLoaiDangChon = "Tất cả"
    private var cheDoDanhSach = "tatca" // tatca, yeuthich, lichsu
    private var viTriNoiBat = 0
    private var menuDangMo = false

    // Lấy đủ 6 món mẫu từ KhoMonAn; không phải thêm món hay thay đổi dữ liệu cũ.
    private val dsNoiBat get() = KhoMonAn.danhSach.take(6)
    private val khiMonThayDoi: () -> Unit = {
        if (::danhSachView.isInitialized) {
            taoTheLoai()
            hienThiMon()
            hienThiNoiBat(viTriNoiBat)
        }
    }
    private val boHenTrinhChieu = Handler(Looper.getMainLooper())
    private val chuKyChuyenMon = 4500L
    private var manHinhDangHien = false

    private val viecTuChuyen = object : Runnable {
        override fun run() {
            if (manHinhDangHien && !menuDangMo && dsNoiBat.size > 1) {
                hienThiNoiBat((viTriNoiBat + 1) % dsNoiBat.size)
            }
        }
    }

    private fun henChuyenMon() {
        boHenTrinhChieu.removeCallbacks(viecTuChuyen)
        if (manHinhDangHien && !menuDangMo && dsNoiBat.size > 1) {
            boHenTrinhChieu.postDelayed(viecTuChuyen, chuKyChuyenMon)
        }
    }


    private val iconLoai = mapOf(
        "Món Gỏi" to R.drawable.ic_loai_goi,
        "Món Kho" to R.drawable.ic_loai_kho,
        "Món Chiên" to R.drawable.ic_loai_chien,
        "Món Nướng" to R.drawable.ic_loai_nuong,
        "Món Canh" to R.drawable.ic_loai_canh,
        "Món Xào" to R.drawable.ic_loai_xao
    )
    private val dsLoai: List<Pair<String, Int>> get() =
        LoaiMonCloud.danhSach().map { ten -> ten to (iconLoai[ten] ?: R.drawable.ic_loai_xao) }

    private val khiLoaiThayDoi: () -> Unit = {
        if (::nhomTheLoai.isInitialized) { taoTheLoai(); hienThiMon() }
    }
    private fun tenTaiKhoan(): String {
        val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        return user?.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: "Người dùng"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Không có chế độ khách: phải đăng nhập Firebase trước khi vào app.
        if (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser == null) {
            startActivity(Intent(this, DangNhapVaiTroActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
            return
        }
        setContentView(R.layout.activity_main)

        danhSachView = findViewById(R.id.danhSachMon)
        nhomTheLoai = findViewById(R.id.nhomTheLoai)
        nhomCham = findViewById(R.id.nhomCham)
        oTimKiem = findViewById(R.id.oTimKiem)
        thongBao = findViewById(R.id.thongBao)
        tieuDeDanhSach = findViewById(R.id.tieuDeDanhSach)
        cuonTrangChu = findViewById(R.id.cuonTrangChu)
        anhNoiBat = findViewById(R.id.anhNoiBat)
        tenNoiBat = findViewById(R.id.tenNoiBat)
        thongTinNoiBat = findViewById(R.id.thongTinNoiBat)
        thoiGianNoiBat = findViewById(R.id.thoiGianNoiBat)
        nutTim = findViewById(R.id.btnYeuThichNoiBat)
        menuBen = findViewById(R.id.menuBen)
        nenCheMenu = findViewById(R.id.nenCheMenu)
        menuNoiDung = findViewById(R.id.menuNoiDung)

        findViewById<View>(R.id.btnMenu).setOnClickListener { moMenu() }
        findViewById<View>(R.id.btnTaiKhoan).setOnClickListener {
            startActivity(Intent(this, TaiKhoanActivity::class.java))
        }
        // Chỉ hiển thị hồ sơ người dùng, không dùng nhãn chế độ khách.
        findViewById<TextView>(R.id.txtEmailMenu).text = tenTaiKhoan()
        findViewById<View>(R.id.btnDongMenu).setOnClickListener { dongMenu() }
        nenCheMenu.setOnClickListener { dongMenu() }
        // Cả biểu tượng tìm kiếm và ô tìm kiếm trên Home đều mở trang riêng.
        findViewById<View>(R.id.btnTimTop).setOnClickListener { moTimKiem() }
        findViewById<View>(R.id.btnLocNhanh).setOnClickListener { moTimKiem(true) }
        findViewById<View>(R.id.khungTimKiemTrangChu).setOnClickListener { moTimKiem() }
        findViewById<View>(R.id.btnTatCaLoai).setOnClickListener { chonLoai("Tất cả") }
        findViewById<View>(R.id.btnTatCaMon).setOnClickListener {
            chonLoai("Tất cả")
            cuonTrangChu.post { cuonTrangChu.smoothScrollTo(0, dp(530)) }
        }

        caiDatVuotMonNoiBat()
        findViewById<View>(R.id.btnNoiBatTruoc).setOnClickListener { chuyenMonNoiBat(-1) }
        findViewById<View>(R.id.btnNoiBatTiep).setOnClickListener { chuyenMonNoiBat(1) }
        findViewById<View>(R.id.btnXemNoiBat).setOnClickListener {
            dsNoiBat.getOrNull(viTriNoiBat)?.let { moChiTiet(it.ma) }
        }
        nutTim.setOnClickListener {
            dsNoiBat.getOrNull(viTriNoiBat)?.let { thayDoiYeuThich(it.ma) }
        }

        // Home chỉ là ô gợi ý; nhập và lọc được xử lý trên TimKiemActivity.
        oTimKiem.isFocusable = false
        oTimKiem.isFocusableInTouchMode = false
        oTimKiem.isCursorVisible = false
        oTimKiem.setOnClickListener { moTimKiem() }

        hienThiNoiBat(savedInstanceState?.getInt("viTriNoiBat", 0) ?: 0)
        taoTheLoai()
        hienThiMon()
    }

    override fun onResume() {
        super.onResume()
        manHinhDangHien = true
        MonAnCloud.dangKy(khiMonThayDoi)
        LoaiMonCloud.dangKy(khiLoaiThayDoi)
        if (::nhomTheLoai.isInitialized) {
            taoTheLoai()
            hienThiMon()
            hienThiNoiBat(viTriNoiBat)
        }
        henChuyenMon()
    }

    override fun onPause() {
        MonAnCloud.huyDangKy(khiMonThayDoi)
        LoaiMonCloud.huyDangKy(khiLoaiThayDoi)
        manHinhDangHien = false
        boHenTrinhChieu.removeCallbacks(viecTuChuyen)
        super.onPause()
    }

    override fun onDestroy() {
        boHenTrinhChieu.removeCallbacks(viecTuChuyen)
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("viTriNoiBat", viTriNoiBat)
        super.onSaveInstanceState(outState)
    }

    private fun chuyenMonNoiBat(buoc: Int) {
        if (dsNoiBat.isEmpty()) return
        val viTriMoi = (viTriNoiBat + buoc + dsNoiBat.size) % dsNoiBat.size
        hienThiNoiBat(viTriMoi)
    }

    // Vuốt ngang trên thẻ ảnh để chuyển; vuốt dọc vẫn cuộn trang chủ bình thường.
    @SuppressLint("ClickableViewAccessibility")
    private fun caiDatVuotMonNoiBat() {
        val khung = findViewById<View>(R.id.khungNoiBat)
        khung.setOnClickListener {
            dsNoiBat.getOrNull(viTriNoiBat)?.let { moChiTiet(it.ma) }
        }
        var chamX = 0f
        var chamY = 0f
        var vuotNgang = false
        khung.setOnTouchListener { view, suKien ->
            when (suKien.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    chamX = suKien.x
                    chamY = suKien.y
                    vuotNgang = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = suKien.x - chamX
                    val dy = suKien.y - chamY
                    if (abs(dx) > dp(18) && abs(dx) > abs(dy) * 1.2f) {
                        vuotNgang = true
                        view.parent.requestDisallowInterceptTouchEvent(true)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = suKien.x - chamX
                    val dy = suKien.y - chamY
                    if (vuotNgang && abs(dx) >= dp(48) && abs(dx) > abs(dy)) {
                        chuyenMonNoiBat(if (dx < 0) 1 else -1)
                    } else if (abs(dx) < dp(12) && abs(dy) < dp(12)) {
                        // Chạm nhẹ vào ảnh = mở công thức đang hiển thị.
                        view.performClick()
                    }
                    view.parent.requestDisallowInterceptTouchEvent(false)
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    view.parent.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }
    }

    private fun hienThiNoiBat(viTri: Int) {
        findViewById<View>(R.id.khungNoiBat).visibility = if (dsNoiBat.isEmpty()) View.GONE else View.VISIBLE
        if (dsNoiBat.isEmpty()) {
            viTriNoiBat = 0
            nhomCham.removeAllViews()
            boHenTrinhChieu.removeCallbacks(viecTuChuyen)
            return
        }
        viTriNoiBat = ((viTri % dsNoiBat.size) + dsNoiBat.size) % dsNoiBat.size
        val mon = dsNoiBat[viTriNoiBat]

        // Dùng ảnh riêng đã tối ưu cho khung ngang; không làm mờ ảnh khi đổi món.
        anhNoiBat.animate().cancel()
        anhNoiBat.alpha = 1f
        val anhCarousel = when (mon.ma) {
            "goi_muc" -> R.drawable.carousel_goi_muc
            "ca_kho" -> R.drawable.carousel_ca_kho
            "tom_chien" -> R.drawable.carousel_tom_chien
            "pizza_chao" -> R.drawable.carousel_pizza_chao
            "canh_chua" -> R.drawable.carousel_canh_chua
            "bo_xao" -> R.drawable.carousel_bo_xao
            else -> mon.anh
        }
        AnhMonOnline.hienThi(anhNoiBat, mon, anhCarousel)

        tenNoiBat.text = mon.ten
        thongTinNoiBat.hienDiem(mon.ma, "  ·  ${mon.loai}")
        val phut = MonAnCloud.thongTin(mon).thoiGianPhut
        thoiGianNoiBat.text = "◷ $phut phút"
        nutTim.text = if (coYeuThich(mon.ma)) "♥" else "♡"
        nutTim.contentDescription = if (coYeuThich(mon.ma)) "Bỏ yêu thích ${mon.ten}" else "Yêu thích ${mon.ten}"
        anhNoiBat.contentDescription = "Ảnh ${mon.ten}"

        nhomCham.removeAllViews()
        dsNoiBat.forEachIndexed { i, moiMon ->
            val dangChon = i == viTriNoiBat
            // Vùng chạm 32dp rộng hơn dấu chấm, dễ nhấn trên điện thoại.
            val nutCham = FrameLayout(this).apply {
                isClickable = true
                isFocusable = true
                contentDescription = "Chọn món ${i + 1} trong ${dsNoiBat.size}: ${moiMon.ten}"
                setOnClickListener { hienThiNoiBat(i) }
            }
            nhomCham.addView(nutCham, LinearLayout.LayoutParams(dp(21), dp(18)))
            val cham = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(9).toFloat()
                    setColor(Color.parseColor(if (dangChon) "#BC4028" else "#F1D9CC"))
                }
            }
            nutCham.addView(cham, FrameLayout.LayoutParams(
                dp(if (dangChon) 15 else 6), dp(6), Gravity.CENTER
            ))
        }
        // Mỗi lần vuốt/nhấn nút/chạm dấu chấm sẽ đếm lại 4,5 giây.
        henChuyenMon()
    }

    private fun taoTheLoai() {
        if (theLoaiDangChon !in LoaiMonCloud.danhSach()) theLoaiDangChon = "Tất cả"
        nhomTheLoai.removeAllViews()
        dsLoai.chunked(3).forEach { nhom ->
            val dong = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            nhomTheLoai.addView(dong, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })

            nhom.forEachIndexed { viTri, (ten, icon) ->
                val khung = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setBackgroundResource(
                        if (cheDoDanhSach == "tatca" && theLoaiDangChon == ten)
                            R.drawable.bg_home_category_selected else R.drawable.bg_home_category
                    )
                    elevation = dp(1).toFloat()
                    setOnClickListener { moTrangTheLoai(ten) }
                }
                dong.addView(khung, LinearLayout.LayoutParams(0, dp(108), 1f).apply {
                    if (viTri < 2) marginEnd = dp(8)
                })

                val hinhTron = FrameLayout(this).apply {
                    setBackgroundResource(R.drawable.bg_home_icon_circle)
                }
                khung.addView(hinhTron, LinearLayout.LayoutParams(dp(52), dp(52)))
                val anh = ImageView(this).apply {
                    setImageResource(icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = ten
                }
                hinhTron.addView(anh, FrameLayout.LayoutParams(dp(47), dp(47), Gravity.CENTER))

                val tenLoai = TextView(this).apply {
                    text = ten
                    textSize = 12f
                    setTextColor(Color.parseColor("#36271F"))
                    gravity = Gravity.CENTER
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                }
                khung.addView(tenLoai, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) })

                val dem = KhoMonAn.danhSach.count { it.loai == ten }
                val soLuong = TextView(this).apply {
                    text = "$dem món"
                    textSize = 10f
                    setTextColor(Color.parseColor("#93847A"))
                    gravity = Gravity.CENTER
                }
                khung.addView(soLuong)
            }
        }
    }

    private fun chonLoai(ten: String) {
        theLoaiDangChon = ten
        cheDoDanhSach = "tatca"
        taoTheLoai()
        hienThiMon()
    }

    private fun hienThiMon() {
        val q = oTimKiem.text.toString().trim()
        val yeuThich = docTap("favorite")
        val lichSu = docTap("history")
        val ketQua = KhoMonAn.danhSach.filter { mon ->
            val dungCheDo = when (cheDoDanhSach) {
                "yeuthich" -> mon.ma in yeuThich
                "lichsu" -> mon.ma in lichSu
                else -> theLoaiDangChon == "Tất cả" || mon.loai == theLoaiDangChon
            }
            dungCheDo && (q.isEmpty() || mon.ten.contains(q, ignoreCase = true) ||
                mon.loai.contains(q, ignoreCase = true) ||
                mon.nguyenLieu.any { it.contains(q, ignoreCase = true) })
        }

        tieuDeDanhSach.text = when (cheDoDanhSach) {
            "yeuthich" -> "Món yêu thích"
            "lichsu" -> "Lịch sử xem món"
            else -> if (theLoaiDangChon == "Tất cả") "Món ăn phổ biến" else theLoaiDangChon
        }
        thongBao.text = "${ketQua.size} công thức • Đồng bộ Firestore"
        danhSachView.removeAllViews()

        if (ketQua.isEmpty()) {
            danhSachView.addView(TextView(this).apply {
                text = if (cheDoDanhSach == "yeuthich")
                    "Chưa có món yêu thích. Hãy bấm ♡ trên món nổi bật."
                else if (cheDoDanhSach == "lichsu")
                    "Bạn chưa xem công thức nào."
                else "Không tìm thấy món phù hợp. Hãy thử từ khóa khác."
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#95867D"))
                setPadding(dp(16), dp(20), dp(16), dp(20))
            })
            return
        }

        ketQua.forEach { mon ->
            val item = LayoutInflater.from(this).inflate(R.layout.item_mon_an, danhSachView, false)
            AnhMonOnline.hienThi(item.findViewById(R.id.anhMon), mon,
                if (mon.ma == "goi_muc") R.drawable.anh_noi_bat_figma else mon.anh)
            item.findViewById<TextView>(R.id.loaiMon).hienDiem(mon.ma, "  ·  ${mon.loai}")
            item.findViewById<TextView>(R.id.tenMon).text = mon.ten
            val info = MonAnCloud.thongTin(mon)
            item.findViewById<TextView>(R.id.soBuoc).text =
                "${mon.cacBuoc.size} bước · ${info.thoiGianPhut} phút · ${info.doKho}"
            item.setOnClickListener { moChiTiet(mon.ma) }
            danhSachView.addView(item)
        }
    }

    private fun moTimKiem(moBoLoc: Boolean = false) {
        startActivity(Intent(this, TimKiemActivity::class.java).apply {
            putExtra("mo_bo_loc", moBoLoc)
        })
    }

    // Nhấn ô thể loại ở Home hoặc mục thể loại trong Menu đều mở trang riêng.
    private fun moTrangTheLoai(tenLoai: String) {
        startActivity(Intent(this, TheLoaiActivity::class.java).putExtra("ten_loai", tenLoai))
    }

    private fun moChiTiet(ma: String) {
        val lichSu = docTap("history")
        lichSu.add(ma)
        luu.edit().putStringSet("history", lichSu).apply()
        startActivity(Intent(this, ChiTietActivity::class.java).putExtra("ma_mon", ma))
    }

    private fun docTap(khoa: String): MutableSet<String> =
        (luu.getStringSet(khoa, emptySet()) ?: emptySet()).toMutableSet()

    private fun coYeuThich(ma: String) = ma in docTap("favorite")

    private fun thayDoiYeuThich(ma: String) {
        val ds = docTap("favorite")
        if (!ds.add(ma)) ds.remove(ma)
        luu.edit().putStringSet("favorite", ds).apply()
        nutTim.text = if (ma in ds) "♥" else "♡"
        if (cheDoDanhSach == "yeuthich") hienThiMon()
        Toast.makeText(this, if (ma in ds) "Đã thêm vào Yêu thích" else "Đã bỏ Yêu thích", Toast.LENGTH_SHORT).show()
    }

    private fun chonLoaiBangDialog() {
        val ten = listOf("Tất cả") + dsLoai.map { it.first }
        AlertDialog.Builder(this)
            .setTitle("Lọc theo thể loại")
            .setItems(ten.toTypedArray()) { _, index ->
                chonLoai(ten[index])
                cuonTrangChu.post { cuonTrangChu.smoothScrollTo(0, dp(525)) }
            }
            .show()
    }

    private fun moMenu() {
        if (menuDangMo) return
        taoMenu()
        menuDangMo = true
        boHenTrinhChieu.removeCallbacks(viecTuChuyen)
        nenCheMenu.visibility = View.VISIBLE
        nenCheMenu.alpha = 0f
        menuBen.visibility = View.VISIBLE
        menuBen.translationX = -dp(286).toFloat()
        nenCheMenu.animate().alpha(1f).setDuration(180).start()
        menuBen.animate().translationX(0f).setDuration(220).start()
    }

    private fun dongMenu() {
        if (!menuDangMo) return
        menuDangMo = false
        henChuyenMon()
        nenCheMenu.animate().alpha(0f).setDuration(170).start()
        menuBen.animate().translationX(-dp(286).toFloat()).setDuration(200).withEndAction {
            if (!menuDangMo) {
                menuBen.visibility = View.GONE
                nenCheMenu.visibility = View.GONE
            }
        }.start()
    }

    private fun taoMenu() {
        // Họ tên hiển thị theo hồ sơ người dùng đã chọn cho bản demo.
        // Trạng thái xác thực thực tế được hiển thị trong TaiKhoanActivity.
        findViewById<TextView>(R.id.txtEmailMenu).text = tenTaiKhoan()
        menuNoiDung.removeAllViews()
        themTheGoiYNoiBat()
        themPhanCach()
        themTieuDeMenu("THỂ LOẠI")
        dsLoai.forEach { (ten, icon) ->
            themMucMenu(ten, icon, "", KhoMonAn.danhSach.count { it.loai == ten }, "#F45672") {
                moTrangTheLoai(ten)
            }
        }
        themPhanCach()
        themTieuDeMenu("BẾP CỦA TÔI")
        themMucMenu("Yêu thích", 0, "♡", docTap("favorite").size, "#A33CC1") {
            startActivity(Intent(this, YeuThichActivity::class.java))
        }
        themMucMenu("Lịch sử", 0, "◷", docTap("history").size, "#4BB77A") {
            startActivity(Intent(this, LichSuActivity::class.java))
        }
        themPhanCach()
        themTieuDeMenu("TÍNH NĂNG KHÁC")
        // Đề xuất món ăn = gửi yêu cầu thêm món mới cho Admin duyệt.
        themMucMenu("Đề xuất món ăn", 0, "▣", null, "#C45437") {
            startActivity(Intent(this, DeXuatMonMoiActivity::class.java))
        }
        themMucMenu("Phản hồi", 0, "□", null, "#C45437") {
            startActivity(Intent(this, PhanHoiActivity::class.java))
        }
        themMucMenu("Liên hệ", 0, "ⓘ", null, "#C45437") {
            startActivity(Intent(this, LienHeActivity::class.java))
        }
        themPhanCach()
        themTieuDeMenu("TÀI KHOẢN")
        themMucMenu("Tài khoản", 0, "♙", null, "#C45437") {
            startActivity(Intent(this, TaiKhoanActivity::class.java))
        }
        themMucMenu("Đổi mật khẩu", 0, "◴", null, "#C45437") {
            startActivity(Intent(this, DoiMatKhauActivity::class.java))
        }
        themMucMenu("Đăng xuất", 0, "⇥", null, "#AB712C") {
            val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
            AlertDialog.Builder(this)
                .setTitle("Đăng xuất CookBook AI?")
                .setMessage("Bạn sẽ về trang chọn đăng nhập. Lịch sử và yêu thích lưu trên máy sẽ không bị xóa.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Đăng xuất") { _, _ ->
                    auth.signOut()
                    getSharedPreferences("cookbook_vai_tro", MODE_PRIVATE)
                        .edit().remove("role").apply()
                    startActivity(Intent(this, DangNhapVaiTroActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                    finish()
                }.show()
        }
    }

    /** Banner nổi bật: Gợi ý món ăn từ các nguyên liệu đang có. */
    private fun themTheGoiYNoiBat() {
        val the = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(13))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#FBE0D1"), Color.parseColor("#FFF0E0"))
            ).apply {
                cornerRadius = dp(17).toFloat()
                setStroke(dp(1), Color.parseColor("#F2C1A9"))
            }
            elevation = dp(2).toFloat()
            isClickable = true
            isFocusable = true
            contentDescription = "Gợi ý món ăn, khám phá công thức theo nguyên liệu"
            setOnClickListener {
                dongMenu()
                startActivity(Intent(this@MainActivity, DeXuatActivity::class.java))
            }
        }
        menuNoiDung.addView(the, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(5)
            bottomMargin = dp(7)
        })
        the.addView(TextView(this).apply {
            text = "✦  KHÁM PHÁ CÙNG AI"
            textSize = 10f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#AD4A2C"))
            letterSpacing = 0.06f
        })
        val dongTen = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        the.addView(dongTen, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        dongTen.addView(TextView(this).apply {
            text = "Gợi ý món ăn"
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#512E20"))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        dongTen.addView(TextView(this).apply {
            text = "➜"
            textSize = 21f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#C44C2C"))
        }, LinearLayout.LayoutParams(dp(28), dp(28)))
        the.addView(TextView(this).apply {
            text = "Có gì nấu nấy • Tìm món ngon theo nguyên liệu bạn có"
            textSize = 11f
            setTextColor(Color.parseColor("#8B5B48"))
            setLineSpacing(dp(2).toFloat(), 1f)
        })
    }

    private fun themTieuDeMenu(ten: String) {
        menuNoiDung.addView(TextView(this).apply {
            text = "▏$ten"
            textSize = 11f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#B8442B"))
            setPadding(dp(3), dp(6), 0, dp(8))
        })
    }

    private fun themPhanCach() {
        menuNoiDung.addView(View(this).apply {
            setBackgroundColor(Color.parseColor("#EADCD4"))
        }, LinearLayout.LayoutParams(-1, dp(1)).apply {
            topMargin = dp(7)
            bottomMargin = dp(8)
        })
    }

    private fun themMucMenu(
        ten: String,
        icon: Int,
        kyTu: String,
        soLuong: Int?,
        mauBadge: String,
        thaoTac: () -> Unit
    ) {
        val hang = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(5), 0, dp(4), 0)
            setOnClickListener {
                dongMenu()
                thaoTac()
            }
        }
        menuNoiDung.addView(hang, LinearLayout.LayoutParams(-1, dp(41)))

        if (icon != 0) {
            hang.addView(ImageView(this).apply {
                setImageResource(icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = ten
            }, LinearLayout.LayoutParams(dp(23), dp(23)).apply { marginEnd = dp(13) })
        } else {
            hang.addView(TextView(this).apply {
                text = kyTu
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor(mauBadge))
                textSize = 19f
            }, LinearLayout.LayoutParams(dp(23), dp(28)).apply { marginEnd = dp(13) })
        }

        hang.addView(TextView(this).apply {
            text = ten
            textSize = 13f
            setTextColor(Color.parseColor("#55483F"))
        }, LinearLayout.LayoutParams(0, -2, 1f))

        if (soLuong != null) {
            val nhan = TextView(this).apply {
                text = soLuong.toString()
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(mauBadge))
                }
            }
            hang.addView(nhan, LinearLayout.LayoutParams(dp(22), dp(22)))
        } else {
            hang.addView(TextView(this).apply {
                text = "›"
                textSize = 21f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#AA9C93"))
            }, LinearLayout.LayoutParams(dp(22), dp(30)))
        }
    }

    private fun nhapPhanHoi() {
        val input = EditText(this).apply {
            hint = "Nhập góp ý cho ứng dụng..."
            setText(luu.getString("phan_hoi", ""))
        }
        AlertDialog.Builder(this)
            .setTitle("Phản hồi")
            .setMessage("Nội dung hiện được lưu trên thiết bị, chưa gửi lên máy chủ.")
            .setView(input)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu") { _, _ ->
                luu.edit().putString("phan_hoi", input.text.toString()).apply()
                Toast.makeText(this, "Đã lưu phản hồi trên thiết bị", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun thongBaoChuaLam(ten: String) {
        AlertDialog.Builder(this)
            .setTitle(ten)
            .setMessage("Màn hình này chưa được triển khai trong giai đoạn chỉnh sửa trang chủ. Các chức năng cũ như xem công thức và nấu ăn vẫn giữ nguyên.")
            .setPositiveButton("Đã hiểu", null)
            .show()
    }

    private fun dp(giaTri: Int): Int = (giaTri * resources.displayMetrics.density + 0.5f).toInt()

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (menuDangMo) dongMenu() else super.onBackPressed()
    }
}
