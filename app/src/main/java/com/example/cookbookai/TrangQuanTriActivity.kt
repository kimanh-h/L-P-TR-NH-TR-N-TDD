package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

/** Trang tổng quan Admin. Giữ cách kiểm tra quyền và dữ liệu Firestore cũ. */
class TrangQuanTriActivity : CookBookActivity() {

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var checked = false

    private val refreshMon: () -> Unit = {
        if (!isFinishing && !isDestroyed) {
            findViewById<TextView>(R.id.txtSoMonQuanTri).text =
                KhoMonAn.danhSach.size.toString()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_trang_quan_tri)
        AdminNav.bind(this, 0)
        findViewById<View>(R.id.adminNoiDung).visibility = View.GONE
        findViewById<View>(R.id.adminBottomNavigation).visibility = View.GONE

        // Bốn thẻ thống kê trước đây không có sự kiện click: đã gắn đầy đủ.
        findViewById<View>(R.id.cardThongKeMon).setOnClickListener {
            open(QuanLyMonAnActivity::class.java)
        }
        findViewById<View>(R.id.cardThongKeLoai).setOnClickListener {
            open(QuanLyTheLoaiAdminActivity::class.java)
        }
        findViewById<View>(R.id.cardThongKeCho).setOnClickListener {
            open(DuyetDeXuatActivity::class.java)
        }
        findViewById<View>(R.id.cardThongKePhanHoi).setOnClickListener {
            open(QuanLyPhanHoiAdminActivity::class.java)
        }

        // Tất cả nút thao tác nhanh đều mở Activity đang có trong project.
        findViewById<View>(R.id.btnQuanLyMonAdmin).setOnClickListener {
            open(QuanLyMonAnActivity::class.java)
        }
        findViewById<View>(R.id.btnThemMonNhanh).setOnClickListener {
            open(SuaMonAdminActivity::class.java)
        }
        findViewById<View>(R.id.btnTheLoaiAdmin).setOnClickListener {
            open(QuanLyTheLoaiAdminActivity::class.java)
        }
        findViewById<View>(R.id.btnDuyetYeuCauAdmin).setOnClickListener {
            open(DuyetDeXuatActivity::class.java)
        }
        findViewById<View>(R.id.btnMoAILocYeuCauAdmin).setOnClickListener {
            if (checked) {
                startActivity(Intent(this, DuyetDeXuatActivity::class.java)
                    .putExtra("mo_ai", true))
            }
        }
        findViewById<View>(R.id.btnQuanLyPhanHoiAdmin).setOnClickListener {
            open(QuanLyPhanHoiAdminActivity::class.java)
        }
        findViewById<View>(R.id.btnXemDanhGiaAdmin).setOnClickListener {
            open(XemDanhGiaAdminActivity::class.java)
        }
        findViewById<View>(R.id.btnXemAppNguoiDung).setOnClickListener {
            open(MainActivity::class.java)
        }
        findViewById<View>(R.id.btnTaiLaiAdmin).setOnClickListener {
            if (checked) loadStats() else checkAdmin()
        }
        findViewById<View>(R.id.btnDangXuatQuanTri).setOnClickListener { logout() }
        checkAdmin()
    }

    override fun onResume() {
        super.onResume()
        MonAnCloud.dangKy(refreshMon)
        if (checked) loadStats()
    }

    override fun onPause() {
        dungThongKe()
        MonAnCloud.huyDangKy(refreshMon)
        super.onPause()
    }

    private fun open(cls: Class<out Activity>) {
        if (checked) startActivity(Intent(this, cls))
    }

    private fun checkAdmin() {
        checked = false
        findViewById<View>(R.id.adminNoiDung).visibility = View.GONE
        findViewById<View>(R.id.adminBottomNavigation).visibility = View.GONE
        val status = findViewById<TextView>(R.id.txtThongBaoAdmin)
        val uid = auth.currentUser?.uid ?: run { login(); return }
        status.text = "Đang kiểm tra quyền quản trị..."
        db.collection("admins").document(uid).get(Source.SERVER)
            .addOnSuccessListener { doc ->
                if (isFinishing || isDestroyed) return@addOnSuccessListener
                if (auth.currentUser?.uid != uid || doc.getString("role") != "admin") {
                    Toast.makeText(this, "Tài khoản không có quyền Admin", Toast.LENGTH_LONG).show()
                    login()
                    return@addOnSuccessListener
                }
                checked = true
                findViewById<View>(R.id.adminNoiDung).visibility = View.VISIBLE
                findViewById<View>(R.id.adminBottomNavigation).visibility = View.VISIBLE
                findViewById<TextView>(R.id.txtEmailQuanTri).text =
                    auth.currentUser?.email ?: "Quản trị viên"
                loadStats()
            }
            .addOnFailureListener {
                if (!isFinishing && !isDestroyed) {
                    status.text = "Không xác minh được quyền. Kiểm tra mạng / Firestore Rules."
                }
            }
    }

    private val thongKe = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()
    private fun dungThongKe() {
        thongKe.forEach { it.remove() }
        thongKe.clear()
    }

    private fun loadStats() {
        if (!checked || isFinishing || isDestroyed) return
        refreshMon()
        val status = findViewById<TextView>(R.id.txtThongBaoAdmin)
        status.text = "Đang làm mới thống kê..."

        dungThongKe()
        val uid = auth.currentUser?.uid ?: return
        fun theoDoi(
            path: String,
            id: Int,
            dem: (List<com.google.firebase.firestore.DocumentSnapshot>) -> Int
        ) {
            thongKe += db.collection(path).addSnapshotListener { snap, error ->

                if (isFinishing || isDestroyed || auth.currentUser?.uid != uid) {
                    return@addSnapshotListener
                }

                val txtThongKe = findViewById<TextView>(id)

                if (error != null) {
                    txtThongKe.text = "—"
                    status.text = "Không tải được thống kê ($path): ${error.localizedMessage ?: "Lỗi kết nối"}"
                    return@addSnapshotListener
                }

                val documents = snap?.documents

                if (documents == null) {
                    txtThongKe.text = "—"
                    status.text = "Không nhận được dữ liệu từ Firestore ($path)."
                    return@addSnapshotListener
                }

                txtThongKe.text = dem(documents).toString()

                if (path == "de_xuat_mon_an") {
                    status.text = "${documents.size} đề xuất món ăn đã ghi nhận"
                }
            }
        }
        theoDoi("de_xuat_mon_an", R.id.txtSoChoDuyetAdmin) { ds ->
            ds.count { it.getString("trangThai") == "Cho duyet" }
        }
        theoDoi("phan_hoi", R.id.txtSoPhanHoiAdmin) { ds ->
            ds.count { (it.getString("trangThai") ?: "Moi") == "Moi" }
        }
        theoDoi("the_loai", R.id.txtSoLoaiAdmin) { ds ->
            (QuanLyTheLoaiAdminActivity.MAC_DINH + ds.mapNotNull {
                it.getString("ten")?.trim()?.takeIf { name -> name.length in 3..60 }
            }).distinct().size
        }
    }

    private fun logout() {
        AlertDialog.Builder(this)
            .setTitle("Đăng xuất tài khoản Admin?")
            .setMessage("Bạn sẽ quay lại màn hình đăng nhập CookBook AI.")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Đăng xuất") { _, _ -> auth.signOut(); login() }
            .show()
    }

    private fun login() {
        getSharedPreferences("cookbook_vai_tro", MODE_PRIVATE)
            .edit().remove("role").apply()
        startActivity(Intent(this, DangNhapVaiTroActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}
