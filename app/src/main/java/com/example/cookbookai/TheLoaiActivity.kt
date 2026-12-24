package com.example.cookbookai

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class TheLoaiActivity : CookBookActivity() {

    private lateinit var danhSachMon: LinearLayout
    private lateinit var tieuDeTrang: TextView
    private lateinit var thongTinSoMon: TextView
    private val luu by lazy { DuLieuCaNhan.prefs(this) }

    private val dsLoai get() = LoaiMonCloud.danhSach()

    private var tenLoai = "Món Gỏi"
    private val khiMonThayDoi: () -> Unit = { if (::danhSachMon.isInitialized) hienThiDanhSach() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_the_loai)

        // Chỉ nhận tên thể loại trong danh sách hợp lệ để không hiển thị nhầm.
        val tenGuiSang = intent.getStringExtra("ten_loai")
        tenLoai = tenGuiSang?.trim()?.takeIf { it.isNotBlank() && it.length <= 60 } ?: "Món Gỏi"

        danhSachMon = findViewById(R.id.dsMonTheoLoai)
        tieuDeTrang = findViewById(R.id.tieuDeTheLoai)
        thongTinSoMon = findViewById(R.id.soMonTrongLoai)
        tieuDeTrang.text = tenLoai

        findViewById<View>(R.id.btnQuayLaiTheLoai).setOnClickListener { finish() }
        findViewById<View>(R.id.btnTroVeTrangChu).setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        MonAnCloud.dangKy(khiMonThayDoi)
        hienThiDanhSach()
    }

    override fun onPause() {
        MonAnCloud.huyDangKy(khiMonThayDoi)
        super.onPause()
    }

    private fun docTap(khoa: String): MutableSet<String> =
        (luu.getStringSet(khoa, emptySet()) ?: emptySet()).toMutableSet()

    private fun thayDoiYeuThich(ma: String): Boolean {
        val ds = docTap("favorite")
        val daThem = if (ds.contains(ma)) {
            ds.remove(ma)
            false
        } else {
            ds.add(ma)
            true
        }
        luu.edit().putStringSet("favorite", ds).apply()
        Toast.makeText(
            this,
            if (daThem) "Đã thêm vào Yêu thích" else "Đã bỏ Yêu thích",
            Toast.LENGTH_SHORT
        ).show()
        return daThem
    }

    private fun moChiTiet(ma: String) {
        val ds = docTap("history")
        ds.add(ma)
        luu.edit().putStringSet("history", ds).apply()
        startActivity(
            Intent(this, ChiTietActivity::class.java).putExtra("ma_mon", ma)
        )
    }

    private fun hienThiDanhSach() {
        val ds = KhoMonAn.danhSach.filter { it.loai == tenLoai }
        val daYeuThich = docTap("favorite")
        thongTinSoMon.text = if (ds.isEmpty()) "0 công thức"
            else "${ds.size} công thức • Chọn món để xem hướng dẫn"
        danhSachMon.removeAllViews()

        if (ds.isEmpty()) {
            val rong = TextView(this).apply {
                text = "Chưa có món thuộc thể loại này."
                textSize = 14f
                setTextColor(Color.parseColor("#96877B"))
                val density = resources.displayMetrics.density
                val ngang = (12 * density + 0.5f).toInt()
                val doc = (48 * density + 0.5f).toInt()
                setPadding(ngang, doc, ngang, doc)
            }
            danhSachMon.addView(rong)
            return
        }

        ds.forEach { mon ->
            val item = LayoutInflater.from(this)
                .inflate(R.layout.item_the_loai, danhSachMon, false)
            AnhMonOnline.hienThi(item.findViewById(R.id.anhMonTheoLoai), mon)
            item.findViewById<TextView>(R.id.tenMonTheoLoai).text = mon.ten.uppercase()
            item.findViewById<TextView>(R.id.nhanLoaiMon).text = tenLoai.uppercase()
            val info = MonAnCloud.thongTin(mon)
            item.findViewById<TextView>(R.id.thoiGianTheoLoai).text = "${info.thoiGianPhut} phút"
            item.findViewById<TextView>(R.id.nhanDoKho).text = info.doKho
            item.findViewById<TextView>(R.id.nhanDanhGia).hienDiem(mon.ma)
            item.findViewById<TextView>(R.id.nhanLuotThich).text =
                if (mon.ma in daYeuThich) "♥ Đã yêu thích" else "♡ Lưu món này"

            val nutTim = item.findViewById<TextView>(R.id.btnTimTheoLoai)
            nutTim.text = if (mon.ma in daYeuThich) "♥" else "♡"
            nutTim.contentDescription = if (mon.ma in daYeuThich)
                "Bỏ yêu thích ${mon.ten}" else "Yêu thích ${mon.ten}"
            nutTim.setOnClickListener {
                val daThem = thayDoiYeuThich(mon.ma)
                nutTim.text = if (daThem) "♥" else "♡"
                nutTim.contentDescription = if (daThem)
                    "Bỏ yêu thích ${mon.ten}" else "Yêu thích ${mon.ten}"
                item.findViewById<TextView>(R.id.nhanLuotThich).text =
                    if (daThem) "♥ Đã yêu thích" else "♡ Lưu món này"
            }
            item.setOnClickListener { moChiTiet(mon.ma) }

            danhSachMon.addView(item)
        }
    }
}
