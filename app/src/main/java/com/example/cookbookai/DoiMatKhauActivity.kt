package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth

/** Xác minh mật khẩu hiện tại trước khi thay đổi, không lưu plaintext. */
class DoiMatKhauActivity : CookBookActivity() {
    private val auth by lazy { FirebaseAuth.getInstance() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_doi_mat_khau)
        findViewById<View>(R.id.btnQuayLaiBep).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnXacNhanDoiMatKhau).setOnClickListener { thucHien() }
        if (auth.currentUser == null) {
            AlertDialog.Builder(this).setTitle("Cần đăng nhập")
                .setMessage("Đăng nhập bằng Email/Password để đổi mật khẩu tài khoản Firebase.")
                .setNegativeButton("Để sau") { _, _ -> finish() }
                .setPositiveButton("Đăng nhập") { _, _ ->
                    startActivity(Intent(this, TaiKhoanActivity::class.java))
                    finish()
                }.show()
        }
    }

    private fun thucHien() {
        val user = auth.currentUser ?: run {
            Toast.makeText(this, "Chưa đăng nhập", Toast.LENGTH_SHORT).show(); return
        }
        val email = user.email ?: run {
            Toast.makeText(this, "Tài khoản này chưa có địa chỉ email", Toast.LENGTH_SHORT).show(); return
        }
        val cu = findViewById<EditText>(R.id.edtMatKhauCu)
        val moi = findViewById<EditText>(R.id.edtMatKhauMoi)
        val lapLai = findViewById<EditText>(R.id.edtNhapLaiMatKhau)
        if (cu.text.isBlank()) { cu.error = "Nhập mật khẩu hiện tại"; return }
        if (moi.text.length < 8) { moi.error = "Mật khẩu mới phải có ít nhất 8 ký tự"; return }
        if (moi.text.toString() == cu.text.toString()) { moi.error = "Hãy chọn mật khẩu mới khác mật khẩu cũ"; return }
        if (moi.text.toString() != lapLai.text.toString()) { lapLai.error = "Hai mật khẩu không khớp"; return }
        val nut = findViewById<Button>(R.id.btnXacNhanDoiMatKhau)
        nut.isEnabled = false
        // Đổi mật khẩu là thao tác nhạy cảm, cần reauthenticate bằng mật khẩu cũ.
        val credential = EmailAuthProvider.getCredential(email, cu.text.toString())
        user.reauthenticate(credential).addOnCompleteListener(this) { check ->
            if (!check.isSuccessful) {
                nut.isEnabled = true
                cu.error = "Xác thực thất bại: ${check.exception?.localizedMessage ?: "Sai mật khẩu"}"
                return@addOnCompleteListener
            }
            user.updatePassword(moi.text.toString()).addOnCompleteListener(this) { done ->
                nut.isEnabled = true
                if (done.isSuccessful) {
                    cu.text.clear(); moi.text.clear(); lapLai.text.clear()
                    Toast.makeText(this, "Đã cập nhật mật khẩu Firebase", Toast.LENGTH_LONG).show()
                    finish()
                } else {
                    Toast.makeText(this, "Chưa đổi được mật khẩu: ${done.exception?.localizedMessage ?: "Thử lại"}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
