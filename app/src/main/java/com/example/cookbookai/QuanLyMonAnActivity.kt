package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import java.text.Normalizer
import java.util.Locale

/** Quản lý 36 món mẫu + các món Admin bổ sung trực tiếp trên Firestore. */
class QuanLyMonAnActivity : CookBookActivity() {
    private lateinit var dsMon: LinearLayout
    private lateinit var txtThongKe: TextView
    private lateinit var edtTim: EditText
    private lateinit var txtTinhTrang: TextView
    private var quyenAdmin = false
    private var loc = 1  // 0: Tất cả, 1: Đang hiển thị, 2: Đã ẩn
    private val onMonUpdate: () -> Unit = { if (quyenAdmin) hienThi() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_quan_ly_mon_an)
        AdminNav.bind(this, 1)
        dsMon = findViewById(R.id.dsMonQuanTri)
        txtThongKe = findViewById(R.id.txtSoMonQuanLy)
        txtTinhTrang = findViewById(R.id.txtTrangThaiCloud)
        edtTim = findViewById(R.id.edtTimMonQuanTri)
        findViewById<View>(R.id.btnQuayLaiQuanLyMon).setOnClickListener { finish() }
        findViewById<View>(R.id.btnThemMonQuanTri).setOnClickListener {
            if (quyenAdmin) startActivity(Intent(this, SuaMonAdminActivity::class.java))
        }
        findViewById<View>(R.id.btnLocTatCaMon).setOnClickListener { loc = 0; hienThi() }
        findViewById<View>(R.id.btnLocDangHienMon).setOnClickListener { loc = 1; hienThi() }
        findViewById<View>(R.id.btnLocDaAnMon).setOnClickListener { loc = 2; hienThi() }
        edtTim.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { if (quyenAdmin) hienThi() }
            override fun afterTextChanged(s: Editable?) {}
        })
        findViewById<View>(R.id.khuVucQuanTriMon).visibility = View.GONE
        kiemTraQuyenAdmin()
    }

    override fun onResume() {
        super.onResume()
        MonAnCloud.dangKy(onMonUpdate)
        if (quyenAdmin) hienThi()
    }
    override fun onPause() {
        MonAnCloud.huyDangKy(onMonUpdate)
        super.onPause()
    }

    private fun kiemTraQuyenAdmin() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) { finish(); return }
        txtTinhTrang.text = "Đang xác minh quyền Admin..."
        FirebaseFirestore.getInstance().collection("admins").document(uid).get(Source.SERVER)
            .addOnSuccessListener { doc ->
                if (isFinishing || isDestroyed) return@addOnSuccessListener
                if (FirebaseAuth.getInstance().currentUser?.uid != uid || doc.getString("role") != "admin") {
                    Toast.makeText(this, "Tài khoản không có quyền quản trị", Toast.LENGTH_LONG).show()
                    finish()
                    return@addOnSuccessListener
                }
                quyenAdmin = true
                findViewById<View>(R.id.khuVucQuanTriMon).visibility = View.VISIBLE
                hienThi()
            }.addOnFailureListener {
                txtTinhTrang.text = "Không xác minh được Admin. Kiểm tra Internet và Firestore Rules."
            }
    }

    private fun khongDau(v: String): String = Normalizer.normalize(
        v.lowercase(Locale.ROOT), Normalizer.Form.NFD
    ).replace(Regex("\\p{M}+"), "").replace('đ','d')

    private fun dp(n: Int): Int = (n * resources.displayMetrics.density + .5f).toInt()

    private fun hienThi() {
        if (!quyenAdmin) return
        val tatCa = KhoMonAn.danhSachQuanTri
        val dangHien = tatCa.count { !MonAnCloud.daAn(it.ma) }
        val daAn = tatCa.size - dangHien
        txtThongKe.text = "$dangHien món đang hiển thị   •   $daAn món đã ẩn"
        txtTinhTrang.text = MonAnCloud.loiGanNhat?.let { "Lỗi đồng bộ: $it" }
            ?: "Dữ liệu được cập nhật từ Firebase Firestore"
        val q = khongDau(edtTim.text.toString().trim())
        val ds = tatCa.filter { mon ->
            (loc == 0 || (loc == 1 && !MonAnCloud.daAn(mon.ma)) ||
                    (loc == 2 && MonAnCloud.daAn(mon.ma))) &&
                    (q.isBlank() || khongDau(mon.ten + " " + mon.loai).contains(q))
        }
        listOf(R.id.btnLocTatCaMon, R.id.btnLocDangHienMon, R.id.btnLocDaAnMon)
            .forEachIndexed { index, id ->
                findViewById<TextView>(id).setTextColor(
                    Color.parseColor(if (index == loc) "#C34E31" else "#917A70")
                )
            }
        dsMon.removeAllViews()
        if (ds.isEmpty()) {
            dsMon.addView(TextView(this).apply {
                text = "Không có công thức phù hợp trong danh sách này."
                textSize = 14f
                setPadding(dp(18), dp(30), dp(18), dp(30))
                setTextColor(Color.parseColor("#907B70"))
            })
            return
        }
        ds.forEach { mon ->
            val item = LayoutInflater.from(this).inflate(R.layout.item_quan_ly_mon, dsMon, false)
            AnhMonOnline.hienThi(item.findViewById<ImageView>(R.id.anhMonAdmin), mon)
            item.findViewById<TextView>(R.id.tenMonAdmin).text = mon.ten
            val an = MonAnCloud.daAn(mon.ma)
            val meta = MonAnCloud.thongTin(mon)
            item.findViewById<TextView>(R.id.thongTinMonAdmin).text =
                "${mon.loai} · ${meta.thoiGianPhut} phút · ${meta.doKho} · ${meta.khauPhan} người" +
                        (if (meta.noiBat) " · ★ Nổi bật" else "") +
                        (if (an) " · ĐÃ ẨN" else " · Công khai")
            item.findViewById<TextView>(R.id.btnSuaMonAdmin).setOnClickListener {
                startActivity(Intent(this, SuaMonAdminActivity::class.java)
                    .putExtra("ma_mon_admin", mon.ma))
            }
            item.findViewById<TextView>(R.id.btnAnMonAdmin).apply {
                text = if (an) "Khôi phục" else "Ẩn món"
                setOnClickListener {
                    AlertDialog.Builder(this@QuanLyMonAnActivity)
                        .setTitle(if (an) "Khôi phục món ăn?" else "Ẩn món khỏi ứng dụng?")
                        .setMessage(mon.ten + if (an) " sẽ xuất hiện lại bên Người dùng."
                        else " sẽ không còn trong Trang chủ, Tìm kiếm, Thể loại.")
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton(if (an) "Khôi phục" else "Ẩn món") { _, _ ->
                            MonAnCloud.anHoacKhoiPhuc(mon, !an) { ok, msg ->
                                Toast.makeText(this@QuanLyMonAnActivity, msg, Toast.LENGTH_LONG).show()
                                if (ok) hienThi()
                            }
                        }.show()
                }
            }
            item.setOnClickListener { xemMonAdmin(mon.ma) }
            dsMon.addView(item)
        }
    }
}
