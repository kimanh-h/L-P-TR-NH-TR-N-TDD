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

class TaiKhoanAdminActivity : CookBookActivity() {
    private val auth by lazy { FirebaseAuth.getInstance() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tai_khoan_admin)
        AdminNav.bind(this, 4)
        findViewById<View>(R.id.btnBackV2).setOnClickListener { finish() }
        findViewById<TextView>(R.id.txtAdminEmailProfile).text = auth.currentUser?.email ?: "Chưa đăng nhập"
        findViewById<View>(R.id.btnAdminXemHoSo).setOnClickListener { info("Email đăng nhập: ${auth.currentUser?.email ?: ""}\nUID: ${auth.currentUser?.uid ?: ""}") }
        findViewById<View>(R.id.btnAdminDoiMatKhau).setOnClickListener { startActivity(Intent(this, DoiMatKhauActivity::class.java)) }
        findViewById<View>(R.id.btnAdminQuyen).setOnClickListener { info("Quyền Admin chỉ cấp từ Firebase Console. Ứng dụng không cho phép tự cấp quyền.") }
        findViewById<View>(R.id.btnAdminCaiDat).setOnClickListener { info("CookBook AI • Trang quản trị. Quản lý món, thể loại, phản hồi và yêu cầu món ăn.") }
        findViewById<View>(R.id.btnAdminDangXuat).setOnClickListener { logout() }
    }
    override fun onResume() {
        super.onResume()
        findViewById<View>(android.R.id.content).visibility = View.INVISIBLE
        check()
    }
    private fun check() {
        val uid = auth.currentUser?.uid ?: run { login(); return }
        FirebaseFirestore.getInstance().collection("admins").document(uid).get(Source.SERVER)
            .addOnSuccessListener(this) {
                if (auth.currentUser?.uid != uid || it.getString("role") != "admin") login()
                else findViewById<View>(android.R.id.content).visibility = View.VISIBLE
            }
            .addOnFailureListener(this) { Toast.makeText(this, "Không xác minh được quyền Admin", Toast.LENGTH_LONG).show(); finish() }
    }
    private fun info(message: String) { AlertDialog.Builder(this).setMessage(message).setPositiveButton("Đã hiểu",null).show() }
    private fun logout() {
        AlertDialog.Builder(this).setTitle("Đăng xuất Quản trị viên?")
            .setNegativeButton("Hủy",null).setPositiveButton("Đăng xuất") { _,_ -> auth.signOut(); login() }.show()
    }
    private fun login() {
        getSharedPreferences("cookbook_vai_tro", MODE_PRIVATE).edit().remove("role").apply()
        startActivity(Intent(this, DangNhapVaiTroActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}
