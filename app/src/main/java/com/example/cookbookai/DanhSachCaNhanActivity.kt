package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Hai trang riêng, cùng dùng một thiết kế thẻ món để đồng bộ Figma. */
abstract class DanhSachCaNhanActivity : CookBookActivity() {
    protected abstract val laLichSu: Boolean
    private lateinit var danhSach: LinearLayout
    private lateinit var soLuong: TextView
    private lateinit var rong: TextView
    private lateinit var xoa: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mon_ca_nhan)
        danhSach = findViewById(R.id.danhSachCaNhan)
        soLuong = findViewById(R.id.txtSoLuongCaNhan)
        rong = findViewById(R.id.txtRongCaNhan)
        xoa = findViewById(R.id.btnXoaLichSu)
        findViewById<View>(R.id.btnQuayLaiBep).setOnClickListener { finish() }
        findViewById<TextView>(R.id.txtTieuDeCaNhan).text = if (laLichSu) "Lịch Sử" else "Yêu Thích"
        findViewById<TextView>(R.id.txtMoTaCaNhan).text = if (laLichSu)
            "Các món bạn đã xem và quá trình nấu gần đây" else "Công thức yêu thích được lưu trên thiết bị"
        xoa.visibility = if (laLichSu) View.VISIBLE else View.GONE
        xoa.setOnClickListener {
            AlertDialog.Builder(this).setTitle("Xóa toàn bộ lịch sử?")
                .setMessage("Các mốc xem và nấu sẽ bị xóa trên thiết bị. Danh sách yêu thích không bị ảnh hưởng.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa") { _, _ ->
                    DuLieuCaNhan.xoaTatCaLichSu(this)
                    hienThi()
                }.show()
        }
    }

    private val capNhat = { hienThi() }

    override fun onPause() {
        MonAnCloud.huyDangKy(capNhat)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        MonAnCloud.dangKy(capNhat)
        hienThi()
    }

    private fun hienThi() {
        val ds = if (laLichSu) DuLieuCaNhan.danhSachLichSu(this)
            else KhoMonAn.danhSach.filter { it.ma in DuLieuCaNhan.yeuThich(this) }
        soLuong.text = if (laLichSu) "Gần đây (${ds.size} món)" else "${ds.size} món đã lưu"
        rong.visibility = if (ds.isEmpty()) View.VISIBLE else View.GONE
        rong.text = if (laLichSu) "Chưa có lịch sử. Hãy mở công thức hoặc bắt đầu nấu một món nhé!"
            else "Chưa có món yêu thích. Bấm ♡ trên món ăn để lưu vào đây."
        xoa.isEnabled = ds.isNotEmpty()
        xoa.alpha = if (ds.isNotEmpty()) 1f else 0.4f
        danhSach.removeAllViews()
        val dinhDang = SimpleDateFormat("HH:mm · dd/MM/yyyy", Locale("vi", "VN"))
        ds.forEach { mon ->
            val card = LayoutInflater.from(this).inflate(R.layout.item_mon_ca_nhan, danhSach, false)
            AnhMonOnline.hienThi(card.findViewById(R.id.anhCaNhan), mon)
            card.findViewById<TextView>(R.id.tenMonCaNhan).text = mon.ten.uppercase(Locale("vi", "VN"))
            card.findViewById<TextView>(R.id.nhanLoaiCaNhan).text = mon.loai.uppercase(Locale("vi", "VN"))
            val phut = MonAnCloud.thongTin(mon).thoiGianPhut
            val ghiChu = if (laLichSu) {
                val thoiDiem = DuLieuCaNhan.thoiGianXem(this, mon.ma)
                "${DuLieuCaNhan.trangThai(this, mon.ma)}  ·  " +
                    (if (thoiDiem > 0L) dinhDang.format(Date(thoiDiem)) else "Dữ liệu cũ")
            } else {
                val hoanThanh = if (DuLieuCaNhan.daHoanThanh(this, mon.ma)) " · Đã hoàn thành" else ""
                "  ·  $phut phút  ·  ${mon.cacBuoc.size} bước$hoanThanh"
            }
            val thongTin = card.findViewById<TextView>(R.id.thongTinCaNhan)
            if (laLichSu) thongTin.text = ghiChu else thongTin.hienDiem(mon.ma, ghiChu)
            val tim = card.findViewById<TextView>(R.id.btnTimCaNhan)
            fun capNhatTim() {
                val thich = mon.ma in DuLieuCaNhan.yeuThich(this)
                tim.text = if (thich) "♥" else "♡"
                tim.setTextColor(Color.parseColor(if (thich) "#198ED7" else "#B9A9A1"))
                tim.contentDescription = if (thich) "Bỏ yêu thích ${mon.ten}" else "Thêm yêu thích ${mon.ten}"
            }
            capNhatTim()
            tim.setOnClickListener {
                val thich = DuLieuCaNhan.daoYeuThich(this, mon.ma)
                Toast.makeText(this, if (thich) "Đã lưu vào Yêu thích" else "Đã bỏ Yêu thích", Toast.LENGTH_SHORT).show()
                if (laLichSu) capNhatTim() else hienThi()
            }
            card.setOnClickListener {
                startActivity(Intent(this, ChiTietActivity::class.java).putExtra("ma_mon", mon.ma))
            }
            if (laLichSu) card.setOnLongClickListener {
                AlertDialog.Builder(this).setTitle("Xóa khỏi lịch sử?").setMessage(mon.ten)
                    .setNegativeButton("Hủy", null).setPositiveButton("Xóa") { _, _ ->
                        DuLieuCaNhan.xoaLichSu(this, mon.ma)
                        hienThi()
                    }.show()
                true
            }
            danhSach.addView(card)
        }
    }
}
