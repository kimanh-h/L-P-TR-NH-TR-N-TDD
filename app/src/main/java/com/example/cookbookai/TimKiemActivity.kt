package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.Normalizer
import java.util.Locale

/** Tìm kiếm riêng, dùng chung dữ liệu món ăn, yêu thích và lịch sử với Home. */
class TimKiemActivity : CookBookActivity() {

    private val loaiMon get() = listOf("Tất cả") + LoaiMonCloud.danhSach()
    private val khiLoaiThayDoi: () -> Unit = {
        if (::cacLoai.isInitialized) { taoTheLoai(); hienThiKetQua() }
    }
    private val luu by lazy { DuLieuCaNhan.prefs(this) }

    private lateinit var oTimKiem: EditText
    private lateinit var cacLoai: LinearLayout
    private lateinit var thanhLoai: HorizontalScrollView
    private lateinit var dsKetQua: LinearLayout
    private lateinit var soKetQua: TextView
    private lateinit var nutSapXep: TextView
    private lateinit var nutXoaLoc: TextView
    private lateinit var thongBaoRong: TextView
    private lateinit var thongTinLoc: TextView

    private var loaiDangChon = "Tất cả"
    // 0: mọi thời gian; 1: <=30 phút; 2: 31-60 phút; 3: >60 phút
    private var locThoiGian = 0
    // 0: thứ tự dữ liệu mẫu; 1: tên; 2: nhanh; 3: lâu
    private var sapXep = 0
    private val khiMonThayDoi: () -> Unit = {
        if (::dsKetQua.isInitialized) { taoTheLoai(); hienThiKetQua() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tim_kiem)

        oTimKiem = findViewById(R.id.oTimKiemRieng)
        cacLoai = findViewById(R.id.nhomLoaiTimKiem)
        thanhLoai = findViewById(R.id.cuonLoaiTimKiem)
        dsKetQua = findViewById(R.id.danhSachKetQuaTimKiem)
        soKetQua = findViewById(R.id.soKetQuaTimKiem)
        nutSapXep = findViewById(R.id.btnSapXepTimKiem)
        nutXoaLoc = findViewById(R.id.btnXoaLocTimKiem)
        thongBaoRong = findViewById(R.id.thongBaoTimKiemRong)
        thongTinLoc = findViewById(R.id.thongTinLocTimKiem)

        loaiDangChon = savedInstanceState?.getString("loai", "Tất cả") ?: "Tất cả"
        locThoiGian = savedInstanceState?.getInt("thoiGian", 0) ?: 0
        sapXep = savedInstanceState?.getInt("sapXep", 0) ?: 0

        findViewById<View>(R.id.btnQuayLaiTimKiem).setOnClickListener { finish() }
        findViewById<View>(R.id.btnLocTimKiem).setOnClickListener { moLocThoiGian() }
        nutSapXep.setOnClickListener { moSapXep() }
        nutXoaLoc.setOnClickListener {
            loaiDangChon = "Tất cả"
            locThoiGian = 0
            sapXep = 0
            oTimKiem.setText("")
            thanhLoai.smoothScrollTo(0, 0)
            taoTheLoai()
            hienThiKetQua()
        }
        oTimKiem.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                hienThiKetQua()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        taoTheLoai()
        hienThiKetQua()
        if (intent.getBooleanExtra("mo_bo_loc", false)) {
            findViewById<View>(R.id.btnLocTimKiem).post { moLocThoiGian() }
        }
    }

    override fun onResume() {
        super.onResume()
        MonAnCloud.dangKy(khiMonThayDoi)
        LoaiMonCloud.dangKy(khiLoaiThayDoi)
        khiMonThayDoi()
    }

    override fun onPause() {
        MonAnCloud.huyDangKy(khiMonThayDoi)
        LoaiMonCloud.huyDangKy(khiLoaiThayDoi)
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("loai", loaiDangChon)
        outState.putInt("thoiGian", locThoiGian)
        outState.putInt("sapXep", sapXep)
        super.onSaveInstanceState(outState)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun taoTheLoai() {
        if (loaiDangChon !in loaiMon) loaiDangChon = "Tất cả"
        cacLoai.removeAllViews()
        loaiMon.forEach { loai ->
            val dem = if (loai == "Tất cả") KhoMonAn.danhSach.size
                else KhoMonAn.danhSach.count { it.loai == loai }
            val dangChon = loai == loaiDangChon
            val nut = TextView(this).apply {
                text = "$loai ($dem)"
                textSize = 12f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor(if (dangChon) "#FFFFFF" else "#654D40"))
                setPadding(dp(12), 0, dp(12), 0)
                setBackgroundResource(
                    if (dangChon) R.drawable.bg_search_chip_active
                    else R.drawable.bg_search_chip
                )
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    loaiDangChon = loai
                    taoTheLoai()
                    hienThiKetQua()
                }
            }
            cacLoai.addView(nut, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(32)
            ).apply { marginEnd = dp(7) })
        }
    }

    private fun moLocThoiGian() {
        val tuyChon = arrayOf(
            "Tất cả thời gian", "Tối đa 30 phút",
            "31 đến 60 phút", "Trên 60 phút"
        )
        AlertDialog.Builder(this)
            .setTitle("Lọc theo thời gian nấu")
            .setSingleChoiceItems(tuyChon, locThoiGian) { dialog, viTri ->
                locThoiGian = viTri
                hienThiKetQua()
                dialog.dismiss()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun moSapXep() {
        val tuyChon = arrayOf(
            "Thứ tự gợi ý", "Tên món A–Z",
            "Nấu nhanh nhất", "Nấu lâu nhất"
        )
        AlertDialog.Builder(this)
            .setTitle("Sắp xếp công thức")
            .setSingleChoiceItems(tuyChon, sapXep) { dialog, viTri ->
                sapXep = viTri
                hienThiKetQua()
                dialog.dismiss()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun soPhut(mon: MonAn): Int = MonAnCloud.thongTin(mon).thoiGianPhut

    private fun boDau(text: String): String = Normalizer.normalize(
        text.lowercase(Locale.ROOT), Normalizer.Form.NFD
    ).replace(Regex("\\p{M}+"), "").replace('đ', 'd')

    private fun docYeuThich(): MutableSet<String> =
        (luu.getStringSet("favorite", emptySet()) ?: emptySet()).toMutableSet()

    private fun thayDoiTim(ma: String): Boolean {
        val ds = docYeuThich()
        val daThem = if (ds.contains(ma)) { ds.remove(ma); false }
            else { ds.add(ma); true }
        luu.edit().putStringSet("favorite", ds).apply()
        Toast.makeText(this,
            if (daThem) "Đã thêm vào Yêu thích" else "Đã bỏ Yêu thích",
            Toast.LENGTH_SHORT
        ).show()
        return daThem
    }

    private fun moChiTiet(ma: String) {
        val ds = (luu.getStringSet("history", emptySet()) ?: emptySet()).toMutableSet()
        ds.add(ma)
        luu.edit().putStringSet("history", ds).apply()
        startActivity(Intent(this, ChiTietActivity::class.java).putExtra("ma_mon", ma))
    }


    private fun hienThiKetQua() {
        // Lấy từ khóa người dùng nhập và bỏ dấu tiếng Việt
        val cacTu = boDau(oTimKiem.text.toString().trim())
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        // Tìm công thức theo tên món hoặc danh mục
        val ketQuaGoc = KhoMonAn.danhSach.filter { mon ->

            val tenMon = boDau(mon.ten)
            val loaiMon = boDau(mon.loai)

            // Mỗi từ khóa phải xuất hiện trong tên món HOẶC danh mục
            val hopTuKhoa = cacTu.all { tuKhoa ->
                tenMon.contains(tuKhoa) || loaiMon.contains(tuKhoa)
            }

            // Lọc theo danh mục được chọn
            val hopLoai = loaiDangChon == "Tất cả" ||
                    mon.loai == loaiDangChon

            // Lọc theo thời gian nấu
            val phut = soPhut(mon)
            val hopThoiGian = when (locThoiGian) {
                1 -> phut <= 30
                2 -> phut in 31..60
                3 -> phut > 60
                else -> true
            }

            hopTuKhoa && hopLoai && hopThoiGian
        }

        // Sắp xếp kết quả
        val ketQua = when (sapXep) {
            1 -> ketQuaGoc.sortedBy { boDau(it.ten) }
            2 -> ketQuaGoc.sortedBy { soPhut(it) }
            3 -> ketQuaGoc.sortedByDescending { soPhut(it) }
            else -> ketQuaGoc
        }

        soKetQua.text = "TẤT CẢ CÔNG THỨC (${ketQua.size} MÓN)"

        nutSapXep.text = when (sapXep) {
            1 -> "Tên A–Z  ⌄"
            2 -> "Nhanh nhất  ⌄"
            3 -> "Lâu nhất  ⌄"
            else -> "Gợi ý  ⌄"
        }

        nutXoaLoc.visibility = if (
            cacTu.isNotEmpty() ||
            loaiDangChon != "Tất cả" ||
            locThoiGian != 0 ||
            sapXep != 0
        ) View.VISIBLE else View.GONE

        thongTinLoc.visibility =
            if (locThoiGian == 0) View.GONE else View.VISIBLE

        thongTinLoc.text = when (locThoiGian) {
            1 -> "Đang lọc: Tối đa 30 phút"
            2 -> "Đang lọc: 31–60 phút"
            3 -> "Đang lọc: Trên 60 phút"
            else -> ""
        }

        dsKetQua.removeAllViews()

        thongBaoRong.visibility =
            if (ketQua.isEmpty()) View.VISIBLE else View.GONE

        if (ketQua.isEmpty()) {
            thongBaoRong.text =
                "Không tìm thấy công thức phù hợp.\nHãy thử tên món hoặc danh mục khác."
            return
        }

        ketQua.forEach { mon ->
            val item = LayoutInflater.from(this)
                .inflate(R.layout.item_tim_kiem, dsKetQua, false)

            AnhMonOnline.hienThi(
                item.findViewById(R.id.anhMonTimKiem),
                mon
            )

            item.findViewById<TextView>(R.id.tenMonTimKiem).text =
                mon.ten.uppercase(Locale.ROOT)

            item.findViewById<TextView>(R.id.loaiMonTimKiem).text =
                mon.loai.uppercase(Locale.ROOT)

            item.findViewById<TextView>(R.id.phutMonTimKiem).text =
                "${soPhut(mon)} phút"

            item.findViewById<TextView>(R.id.doKhoMonTimKiem).text =
                if (mon.cacBuoc.size >= 5 || soPhut(mon) >= 45)
                    "Trung bình"
                else
                    "Dễ làm"

            item.findViewById<TextView>(R.id.buocMonTimKiem).text =
                "${mon.cacBuoc.size} bước"

            val nutTim = item.findViewById<TextView>(R.id.timMonTimKiem)

            fun hienTim(daLuu: Boolean) {
                nutTim.text = if (daLuu) "♥" else "♡"

                nutTim.setTextColor(
                    Color.parseColor(
                        if (daLuu) "#C34A34" else "#B9A9A1"
                    )
                )

                nutTim.contentDescription =
                    if (daLuu) "Bỏ yêu thích ${mon.ten}"
                    else "Lưu ${mon.ten} vào yêu thích"
            }

            hienTim(mon.ma in docYeuThich())

            nutTim.setOnClickListener {
                hienTim(thayDoiTim(mon.ma))
            }

            item.setOnClickListener {
                moChiTiet(mon.ma)
            }

            dsKetQua.addView(item)
        }
    }


}
