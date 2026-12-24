package com.example.cookbookai

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

/** Quản trị xem nhận xét thực tế của từng món từ Firestore (chưa duyệt/xóa). */
class XemDanhGiaAdminActivity : CookBookActivity() {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private lateinit var monSpinner: Spinner
    private lateinit var danhSach: LinearLayout
    private lateinit var thongKe: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_xem_danh_gia_admin)
        AdminNav.bind(this, 4)
        monSpinner = findViewById(R.id.spinnerMonDanhGiaAdmin)
        danhSach = findViewById(R.id.danhSachDanhGiaAdmin)
        thongKe = findViewById(R.id.txtThongKeDanhGiaAdmin)
        findViewById<View>(R.id.btnQuayLaiDanhGiaAdmin).setOnClickListener { finish() }
        capNhatMon()
        monSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                taiDanhGia(position)
            }
        }
        kiemTraAdmin()
    }

    private var dangHien = false
    private var theoDoi: com.google.firebase.firestore.ListenerRegistration? = null
    private var dsMon = emptyList<MonAn>()
    private val capNhatMon: () -> Unit = {
        theoDoi?.remove()
        val ma = dsMon.getOrNull(monSpinner.selectedItemPosition)?.ma
        dsMon = KhoMonAn.danhSach
        monSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item,
            dsMon.map { it.ten })
        if (dsMon.isEmpty()) {
            danhSach.removeAllViews()
            thongKe.text = "Chưa có món ăn"
        } else monSpinner.setSelection(dsMon.indexOfFirst { it.ma == ma }.coerceAtLeast(0))
    }

    override fun onResume() {
        super.onResume()
        dangHien = true
        MonAnCloud.dangKy(capNhatMon)
        capNhatMon()
    }

    override fun onPause() {
        dangHien = false
        theoDoi?.remove()
        MonAnCloud.huyDangKy(capNhatMon)
        super.onPause()
    }

    private var daXacMinh = false
    private fun kiemTraAdmin() {
        val uid = auth.currentUser?.uid ?: run { finish(); return }
        findViewById<View>(R.id.noiDungDanhGiaAdmin).visibility = View.GONE
        thongKe.text = "Đang xác minh quyền Admin..."
        db.collection("admins").document(uid).get(Source.SERVER)
            .addOnSuccessListener { doc ->
                if (isFinishing || isDestroyed) return@addOnSuccessListener
                if (doc.getString("role") != "admin" || auth.currentUser?.uid != uid) {
                    Toast.makeText(this, "Bạn không có quyền quản trị", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    daXacMinh = true
                    findViewById<View>(R.id.noiDungDanhGiaAdmin).visibility = View.VISIBLE
                    taiDanhGia(monSpinner.selectedItemPosition.coerceAtLeast(0))
                }
            }.addOnFailureListener {
                Toast.makeText(this, "Không xác minh được quyền Admin", Toast.LENGTH_LONG).show()
                finish()
            }
    }

    private fun taiDanhGia(position: Int) {
        if (!daXacMinh || !dangHien) return
        theoDoi?.remove()
        val mon = dsMon.getOrNull(position) ?: return
        val maDangXem = mon.ma
        thongKe.text = "Đang tải đánh giá của ${mon.ten}..."
        danhSach.removeAllViews()
        theoDoi = db.collection("danh_gia_cong_thuc").document(mon.ma).collection("nguoi_dung")
            .addSnapshotListener { ketQua, error ->
                if (!dangHien || isFinishing || isDestroyed ||
                    dsMon.getOrNull(monSpinner.selectedItemPosition)?.ma != maDangXem) return@addSnapshotListener
                danhSach.removeAllViews()
                if (error != null || ketQua == null) {
                    thongKe.text = "Không tải được đánh giá. Kiểm tra Firestore và Internet."
                    return@addSnapshotListener
                }
                val ds = ketQua.documents.filter { (it.get("diem") as? Number)?.toInt() in 1..5 }
                val tb = if (ds.isEmpty()) 0.0 else ds.sumOf { it.getLong("diem")?.toInt() ?: 0 }.toDouble() / ds.size
                thongKe.text = if (ds.isEmpty()) "Chưa có đánh giá cho món này." else
                    "${ds.size} đánh giá  •  Điểm trung bình: %.1f/5".format(tb)
                ds.forEach { doc ->
                    val diem = (doc.getLong("diem") ?: 0L).toInt().coerceIn(0, 5)
                    val the = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(14), dp(13), dp(14), dp(13))
                        background = GradientDrawable().apply {
                            cornerRadius = dp(16).toFloat()
                            setColor(Color.WHITE)
                            setStroke(dp(1), Color.parseColor("#F1DFD3"))
                        }
                    }
                    val ten = TextView(this).apply {
                        text = "${doc.getString("tenHienThi") ?: "Người dùng"}  ·  " + "★".repeat(diem)
                        textSize = 14f; setTextColor(Color.parseColor("#A95432"))
                    }
                    the.addView(ten)
                    the.addView(TextView(this).apply {
                        text = doc.getString("nhanXet")?.ifBlank { "Chỉ đánh giá sao" } ?: "Chỉ đánh giá sao"
                        textSize = 14f
                        setPadding(0, dp(8), 0, 0)
                        setTextColor(Color.parseColor("#413025"))
                    })
                    danhSach.addView(the, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
                }
            }
    }

    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
}
