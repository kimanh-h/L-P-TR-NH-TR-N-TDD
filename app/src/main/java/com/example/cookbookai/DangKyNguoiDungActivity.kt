package com.example.cookbookai

import android.app.Activity
import android.os.Bundle
import android.text.method.PasswordTransformationMethod
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.UserProfileChangeRequest

/** Đăng ký tài khoản Người dùng; không ghi hoặc cấp quyền vào collection admins. */
class DangKyNguoiDungActivity : CookBookActivity() {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private lateinit var hoTen: EditText
    private lateinit var email: EditText
    private lateinit var matKhau: EditText
    private lateinit var xacNhan: EditText
    private lateinit var btnTao: Button
    private lateinit var btnLai: TextView
    private lateinit var btnDangNhap: TextView
    private lateinit var chkHien: CheckBox
    private lateinit var thongBao: TextView
    private var dangXuLy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dang_ky_nguoi_dung)
        hoTen = findViewById(R.id.edtDangKyHoTen)
        email = findViewById(R.id.edtDangKyEmail)
        matKhau = findViewById(R.id.edtDangKyMatKhau)
        xacNhan = findViewById(R.id.edtDangKyXacNhanMatKhau)
        btnTao = findViewById(R.id.btnTaoTaiKhoanNguoiDung)
        btnLai = findViewById(R.id.btnQuayLaiDangNhap)
        btnDangNhap = findViewById(R.id.btnDaCoTaiKhoan)
        chkHien = findViewById(R.id.chkHienMatKhauDangKy)
        thongBao = findViewById(R.id.txtTrangThaiDangKy)
        matKhau.isSaveEnabled = false
        xacNhan.isSaveEnabled = false
        btnLai.setOnClickListener { if (!dangXuLy) finish() }
        btnDangNhap.setOnClickListener { if (!dangXuLy) finish() }
        chkHien.setOnCheckedChangeListener { _, hien ->
            val che = if (hien) null else PasswordTransformationMethod.getInstance()
            matKhau.transformationMethod = che
            xacNhan.transformationMethod = che
            matKhau.setSelection(matKhau.length())
            xacNhan.setSelection(xacNhan.length())
        }
        btnTao.setOnClickListener { taoTaiKhoan() }
    }

    private fun khoaForm(khoa: Boolean) {
        dangXuLy = khoa
        listOf<View>(hoTen, email, matKhau, xacNhan, btnTao, btnLai, btnDangNhap, chkHien)
            .forEach { it.isEnabled = !khoa }
        btnTao.alpha = if (khoa) 0.65f else 1f
        btnTao.text = if (khoa) "Đang tạo tài khoản…" else "Tạo tài khoản"
    }

    private fun loi(o: EditText, noiDung: String) {
        o.error = noiDung
        o.requestFocus()
        thongBao.text = noiDung
    }

    private fun taoTaiKhoan() {
        if (dangXuLy) return
        val ten = hoTen.text.toString().trim().replace(Regex("\\s+"), " ")
        val diaChi = email.text.toString().trim()
        val pass = matKhau.text.toString()
        val nhapLai = xacNhan.text.toString()
        if (ten.length !in 2..50) { loi(hoTen, "Họ tên phải có từ 2 đến 50 ký tự."); return }
        if (!Patterns.EMAIL_ADDRESS.matcher(diaChi).matches()) { loi(email, "Vui lòng nhập email hợp lệ."); return }
        if (pass.length < 6 || pass.isBlank()) { loi(matKhau, "Mật khẩu phải có ít nhất 6 ký tự."); return }
        if (pass != nhapLai) { loi(xacNhan, "Hai mật khẩu không khớp."); return }
        if (auth.currentUser != null) {
            thongBao.text = "Bạn đang có phiên đăng nhập. Hãy đăng xuất trước khi tạo tài khoản mới."
            return
        }
        khoaForm(true)
        thongBao.text = "Đang kết nối Firebase…"
        // Không gắn listener với Activity để thao tác tạo tài khoản vẫn được hoàn tất
        // và phiên xác thực được đóng kể cả khi Activity bị hệ thống tạo lại.
        auth.createUserWithEmailAndPassword(diaChi, pass).addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                if (isFinishing || isDestroyed) return@addOnCompleteListener
                khoaForm(false)
                thongBao.text = when (task.exception) {
                    is FirebaseAuthUserCollisionException -> "Email đã được đăng ký. Hãy đăng nhập hoặc dùng email khác."
                    is FirebaseAuthWeakPasswordException -> "Mật khẩu chưa đáp ứng chính sách bảo mật. Hãy dùng mật khẩu mạnh hơn."
                    is FirebaseAuthInvalidCredentialsException -> "Email hoặc mật khẩu không hợp lệ."
                    is FirebaseNetworkException -> "Không kết nối được mạng. Hãy thử lại."
                    is FirebaseTooManyRequestsException -> "Có quá nhiều yêu cầu. Hãy thử lại sau."
                    else -> "Chưa tạo được tài khoản. Kiểm tra kết nối và Firebase Authentication."
                }
                return@addOnCompleteListener
            }
            val user = task.result?.user
            if (user == null) {
                if (!isFinishing && !isDestroyed) {
                    khoaForm(false)
                    thongBao.text = "Chưa xác nhận được tài khoản. Hãy kiểm tra email bằng màn hình đăng nhập."
                }
                return@addOnCompleteListener
            }
            val profile = UserProfileChangeRequest.Builder().setDisplayName(ten).build()
            user.updateProfile(profile).addOnCompleteListener { updated ->
                // Firebase tự đăng nhập sau createUser. Đóng phiên mới để người dùng
                // đăng nhập bằng luồng phân quyền hiện có, không tự gán vai trò Admin.
                if (auth.currentUser?.uid == user.uid) {
                    auth.signOut()
                    getSharedPreferences("cookbook_vai_tro", MODE_PRIVATE).edit().remove("role").apply()
                }
                if (!isFinishing && !isDestroyed) {
                    matKhau.text.clear()
                    xacNhan.text.clear()
                    val msg = if (updated.isSuccessful) "Đăng ký thành công! Hãy đăng nhập bằng tài khoản mới."
                    else "Tài khoản đã tạo, nhưng chưa lưu được họ tên. Bạn vẫn có thể đăng nhập."
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (!dangXuLy) super.onBackPressed()
    }
}
