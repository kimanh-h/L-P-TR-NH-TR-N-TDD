package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Hồ sơ cá nhân Phạm Phương Nhi; email và ngày tạo lấy từ tài khoản Firebase thật. */
class TaiKhoanActivity : CookBookActivity() {

    private val auth by lazy { FirebaseAuth.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tai_khoan)

        findViewById<View>(R.id.btnQuayLaiBep).setOnClickListener { finish() }
        findViewById<View>(R.id.btnLienKetTaiKhoan).setOnClickListener { moDangNhapFirebase() }
        capNhatHoSo()
    }

    override fun onResume() {
        super.onResume()
        capNhatHoSo()
    }

    private fun capNhatHoSo() {
        val user = auth.currentUser
        // Không tự tạo email hoặc tự nhận rằng đã đăng nhập.
        val ten = user?.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore('@')?.takeIf { it.isNotBlank() }
            ?: "Người dùng"
        findViewById<TextView>(R.id.txtHoTenTaiKhoan).text = ten
        findViewById<TextView>(R.id.txtTenChiTietTaiKhoan).text = ten
        findViewById<TextView>(R.id.txtEmailHoSo).text = user?.email ?: "Chưa liên kết email Firebase"
        findViewById<TextView>(R.id.txtTrangThaiHoSo).text =
            if (user != null) "Đã đăng nhập Firebase" else "Chưa đăng nhập Firebase"

        val ngayTao = user?.metadata?.creationTimestamp ?: 0L
        findViewById<TextView>(R.id.txtNgayTaoHoSo).text =
            if (ngayTao > 0L) {
                SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN")).format(Date(ngayTao))
            } else {
                "Chưa có thông tin"
            }

        findViewById<View>(R.id.btnLienKetTaiKhoan).visibility =
            if (user == null) View.VISIBLE else View.GONE
        findViewById<TextView>(R.id.txtGhiChuHoSo).text =
            if (user == null) {
                "Tên hồ sơ được đặt theo mẫu. Để dùng Đổi mật khẩu và Đăng xuất thật, hãy đăng nhập tài khoản Firebase của bạn."
            } else {
                "Email và ngày tạo tài khoản được lấy từ Firebase. Tính năng quản trị Admin sẽ làm sau."
            }
    }

    /** Chỉ dùng để liên kết tài khoản Firebase hiện có, không tạo tài khoản giả. */
    private fun moDangNhapFirebase() {
        val noiDung = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(10), dp(24), 0)
        }

        val nhapEmail = EditText(this).apply {
            hint = "Email Firebase"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setSingleLine(true)
        }
        val nhapMatKhau = EditText(this).apply {
            hint = "Mật khẩu"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        noiDung.addView(nhapEmail, LinearLayout.LayoutParams(-1, dp(52)))
        noiDung.addView(nhapMatKhau, LinearLayout.LayoutParams(-1, dp(52)))

        val dialog = AlertDialog.Builder(this)
            .setTitle("Đăng nhập tài khoản của tôi")
            .setMessage("Sử dụng Email/Password đã có trong Firebase Authentication.")
            .setView(noiDung)
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Đăng nhập", null)
            .create()

        dialog.setOnShowListener {
            val nut = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            nut.setOnClickListener {
                val email = nhapEmail.text.toString().trim()
                val matKhau = nhapMatKhau.text.toString()
                if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    nhapEmail.error = "Email không hợp lệ"
                    return@setOnClickListener
                }
                if (matKhau.isEmpty()) {
                    nhapMatKhau.error = "Nhập mật khẩu"
                    return@setOnClickListener
                }
                nut.isEnabled = false
                auth.signInWithEmailAndPassword(email, matKhau)
                    .addOnCompleteListener(this) { task ->
                        nut.isEnabled = true
                        if (task.isSuccessful) {
                            nhapMatKhau.text.clear()
                            dialog.dismiss()
                            capNhatHoSo()
                            Toast.makeText(this, "Đã liên kết tài khoản Firebase", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(
                                this,
                                "Đăng nhập thất bại: ${task.exception?.localizedMessage ?: "Kiểm tra tài khoản hoặc kết nối mạng"}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
            }
        }
        dialog.show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()
}
