
package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

class DangNhapVaiTroActivity : CookBookActivity() {

    private val auth by lazy {
        FirebaseAuth.getInstance()
    }

    private val db by lazy {
        FirebaseFirestore.getInstance()
    }

    private val tuyChon by lazy {
        getSharedPreferences("cookbook_vai_tro", MODE_PRIVATE)
    }

    private lateinit var oEmail: EditText
    private lateinit var oMatKhau: EditText
    private lateinit var chuThongBao: TextView
    private lateinit var nutDangNhap: Button
    private lateinit var nutDangKy: TextView
    private lateinit var nutTiepTuc: TextView
    private lateinit var khungNguoiDung: LinearLayout
    private lateinit var khungAdmin: LinearLayout

    private var chonAdmin = false
    private var dangXuLy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dang_nhap_vai_tro)

        oEmail = findViewById(R.id.edtEmailVaiTro)
        oMatKhau = findViewById(R.id.edtMatKhauVaiTro)
        chuThongBao = findViewById(R.id.txtTrangThaiDangNhap)
        nutDangNhap = findViewById(R.id.btnDangNhapVaiTro)
        nutDangKy = findViewById(R.id.btnDangKyNguoiDung)
        nutTiepTuc = findViewById(R.id.btnTiepTucTaiKhoan)
        khungNguoiDung = findViewById(R.id.chonVaiTroNguoiDung)
        khungAdmin = findViewById(R.id.chonVaiTroAdmin)

        khungNguoiDung.setOnClickListener {
            chonVaiTro(false)
        }

        khungAdmin.setOnClickListener {
            chonVaiTro(true)
        }

        nutDangNhap.setOnClickListener {
            dangNhap()
        }

        nutDangKy.setOnClickListener {
            startActivity(
                Intent(this, DangKyNguoiDungActivity::class.java)
            )
        }

        nutTiepTuc.setOnClickListener {
            vaoTuPhienHienTai()
        }

        findViewById<TextView>(
            R.id.btnQuenMatKhauVaiTro
        ).setOnClickListener {
            quenMatKhau()
        }

        chonVaiTro(
            tuyChon.getString("role", "user") == "admin"
        )

        val daDangNhap = auth.currentUser

        if (daDangNhap != null) {

            nutTiepTuc.visibility = View.VISIBLE

            nutTiepTuc.text =
                "Tiếp tục với ${daDangNhap.email ?: "tài khoản hiện tại"}"

            when (tuyChon.getString("role", "")) {

                "user" -> moTrang(
                    MainActivity::class.java,
                    "user"
                )

                "admin" -> xacMinhAdmin {
                    moTrang(
                        TrangQuanTriActivity::class.java,
                        "admin"
                    )
                }
            }

        } else {
            nutTiepTuc.visibility = View.GONE
        }
    }

    // Chọn vai trò đăng nhập
    private fun chonVaiTro(admin: Boolean) {

        if (dangXuLy) return
        chonAdmin = admin

        veKhung(khungNguoiDung, !admin)
        veKhung(khungAdmin, admin)

        nutDangKy.visibility =
            if (admin) View.GONE else View.VISIBLE

        chuThongBao.text = if (admin) {
            "Quản trị viên phải có tài khoản được cấp quyền trong Firestore."
        } else {
            "Đăng nhập để lưu và đánh giá công thức nấu ăn."
        }
    }

    private fun veKhung(
        khung: LinearLayout,
        duocChon: Boolean
    ) {

        khung.background = GradientDrawable().apply {

            cornerRadius = dp(17).toFloat()

            setColor(
                Color.parseColor(
                    if (duocChon) "#FFF0E7"
                    else "#FFFFFF"
                )
            )

            setStroke(
                dp(if (duocChon) 2 else 1),
                Color.parseColor(
                    if (duocChon) "#C95737"
                    else "#EEDFD6"
                )
            )
        }
    }

    private fun khoaNut(khoa: Boolean) {

        dangXuLy = khoa

        khungNguoiDung.isEnabled = !khoa
        khungAdmin.isEnabled = !khoa
        nutDangNhap.isEnabled = !khoa
        nutDangKy.isEnabled = !khoa
        nutTiepTuc.isEnabled = !khoa

        findViewById<TextView>(
            R.id.btnQuenMatKhauVaiTro
        ).isEnabled = !khoa

        nutDangNhap.text =
            if (khoa) "Đang xác thực..."
            else "Đăng nhập"
    }

    private fun layEmail(): String? {

        val email = oEmail.text.toString().trim()

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            oEmail.error = "Hãy nhập email hợp lệ"

            return null
        }

        return email
    }

    // Đăng nhập Firebase
    private fun dangNhap() {

        if (dangXuLy) return

        val email = layEmail() ?: return
        val pass = oMatKhau.text.toString()

        if (pass.isBlank()) {

            oMatKhau.error = "Hãy nhập mật khẩu"

            return
        }

        khoaNut(true)

        auth.signInWithEmailAndPassword(email, pass)
            .addOnCompleteListener(this) { task ->

                if (task.isSuccessful) {

                    oMatKhau.text.clear()
                    vaoTheoVaiTro()

                } else {

                    khoaNut(false)

                    chuThongBao.text =
                        "Đăng nhập thất bại. Kiểm tra email, mật khẩu và Internet."
                }
            }
    }

    // Đăng ký tài khoản
    private fun dangKyNguoiDung() {

        if (dangXuLy || chonAdmin) return

        val email = layEmail() ?: return
        val pass = oMatKhau.text.toString()

        if (pass.length < 6) {

            oMatKhau.error =
                "Mật khẩu cần ít nhất 6 ký tự"

            return
        }

        khoaNut(true)

        auth.createUserWithEmailAndPassword(email, pass)
            .addOnCompleteListener(this) { task ->

                if (task.isSuccessful) {

                    oMatKhau.text.clear()

                    moTrang(
                        MainActivity::class.java,
                        "user"
                    )

                } else {

                    khoaNut(false)

                    chuThongBao.text =
                        "Không tạo được tài khoản: ${
                            task.exception?.localizedMessage
                                ?: "Hãy thử lại"
                        }"
                }
            }
    }

    private fun vaoTuPhienHienTai() {

        if (auth.currentUser == null) {

            nutTiepTuc.visibility = View.GONE

            chuThongBao.text =
                "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."

            return
        }

        khoaNut(true)
        vaoTheoVaiTro()
    }

    private fun vaoTheoVaiTro() {

        if (chonAdmin) {

            xacMinhAdmin {

                moTrang(
                    TrangQuanTriActivity::class.java,
                    "admin"
                )
            }

        } else {

            moTrang(
                MainActivity::class.java,
                "user"
            )
        }
    }

    // Xác minh quyền quản trị viên
    private fun xacMinhAdmin(khiHopLe: () -> Unit) {

        val uid = auth.currentUser?.uid ?: run {

            khoaNut(false)

            chuThongBao.text =
                "Chưa đăng nhập Firebase."

            return
        }

        db.collection("admins")
            .document(uid)
            .get(Source.SERVER)

            .addOnSuccessListener { doc ->

                if (isFinishing || isDestroyed)
                    return@addOnSuccessListener

                if (doc.getString("role") == "admin") {

                    khiHopLe()

                } else {

                    khoaNut(false)

                    tuyChon.edit()
                        .remove("role")
                        .apply()

                    chuThongBao.text =
                        "Tài khoản này chưa được cấp quyền Admin. Chọn Người dùng để vào ứng dụng."
                }
            }

            .addOnFailureListener {

                if (isFinishing || isDestroyed)
                    return@addOnFailureListener

                khoaNut(false)

                chuThongBao.text =
                    "Không xác minh được quyền Admin. Kiểm tra Firestore Rules và mạng."
            }
    }

    // ==========================
    // CHỨC NĂNG QUÊN MẬT KHẨU
    // ==========================

    private fun quenMatKhau() {

        if (dangXuLy) return

        val mauCam = Color.parseColor("#C95637")
        val mauChu = Color.parseColor("#3B2921")

        val noiDung = LinearLayout(this).apply {

            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(24),
                dp(8),
                dp(24),
                dp(8)
            )
        }

        val huongDan = TextView(this).apply {

            text =
                "Nhập email đã đăng ký để nhận liên kết đặt lại mật khẩu."

            textSize = 14f

            setTextColor(mauChu)
        }

        val emailNhap = EditText(this).apply {

            hint = "Nhập email của bạn"

            inputType =
                InputType.TYPE_CLASS_TEXT or
                        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS

            setSingleLine(true)

            textSize = 14f

            setTextColor(mauChu)

            setHintTextColor(
                Color.parseColor("#AD9688")
            )

            setPadding(
                dp(14),
                dp(12),
                dp(14),
                dp(12)
            )

            background = GradientDrawable().apply {

                cornerRadius = dp(12).toFloat()

                setColor(Color.WHITE)

                setStroke(
                    dp(1),
                    Color.parseColor("#E0CDC1")
                )
            }

            setText(
                oEmail.text.toString().trim()
            )

            setSelection(text.length)
        }

        val trangThai = TextView(this).apply {

            textSize = 13f

            setTextColor(mauCam)

            visibility = View.GONE

            accessibilityLiveRegion =
                View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        noiDung.addView(huongDan)

        noiDung.addView(
            emailNhap,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(14)
            }
        )

        noiDung.addView(
            trangThai,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        )

        val hopThoai = AlertDialog.Builder(this)

            .setTitle("Quên mật khẩu?")

            .setView(noiDung)

            .setNegativeButton("Hủy", null)

            .setPositiveButton("Gửi liên kết", null)

            .create()

        hopThoai.setOnShowListener {

            hopThoai.window?.setBackgroundDrawable(

                GradientDrawable().apply {

                    cornerRadius = dp(20).toFloat()

                    setColor(
                        Color.parseColor("#FFF8F4")
                    )
                }
            )

            val nutGui = hopThoai.getButton(
                AlertDialog.BUTTON_POSITIVE
            )

            val nutHuy = hopThoai.getButton(
                AlertDialog.BUTTON_NEGATIVE
            )

            nutGui.setTextColor(mauCam)
            nutHuy.setTextColor(mauChu)

            nutGui.setOnClickListener {

                if (dangXuLy)
                    return@setOnClickListener

                val email =
                    emailNhap.text.toString().trim()

                // Kiểm tra email
                if (!Patterns.EMAIL_ADDRESS
                        .matcher(email).matches()
                ) {

                    emailNhap.error =
                        "Hãy nhập email hợp lệ"

                    emailNhap.requestFocus()

                    return@setOnClickListener
                }

                khoaNut(true)

                emailNhap.isEnabled = false

                nutGui.isEnabled = false
                nutGui.text = "Đang gửi..."

                nutHuy.isEnabled = false

                hopThoai.setCancelable(false)
                hopThoai.setCanceledOnTouchOutside(false)

                trangThai.visibility = View.VISIBLE

                trangThai.text =
                    "Đang gửi yêu cầu tới Firebase..."

                // Email đặt lại mật khẩu bằng tiếng Việt
                auth.setLanguageCode("vi")

                auth.sendPasswordResetEmail(email)

                    .addOnCompleteListener { task ->

                        if (isFinishing || isDestroyed)
                            return@addOnCompleteListener

                        khoaNut(false)

                        if (!hopThoai.isShowing)
                            return@addOnCompleteListener

                        if (
                            task.isSuccessful ||
                            task.exception is FirebaseAuthInvalidUserException
                        ) {

                            oEmail.setText(email)
                            oMatKhau.text.clear()

                            chuThongBao.text =
                                "Đã xử lý yêu cầu đặt lại mật khẩu. Hãy kiểm tra email."

                            hopThoai.dismiss()

                            AlertDialog.Builder(this)

                                .setTitle("Kiểm tra email")

                                .setMessage(
                                    "Nếu email này đã đăng ký và đủ điều kiện, " +
                                            "bạn sẽ nhận được liên kết đặt lại mật khẩu.\n\n" +
                                            "Hãy kiểm tra Hộp thư đến và Thư rác.\n\n" +
                                            "Sau khi đặt mật khẩu mới, quay lại ứng dụng để đăng nhập."
                                )

                                .setPositiveButton(
                                    "Đã hiểu",
                                    null
                                )

                                .show()

                                .getButton(
                                    AlertDialog.BUTTON_POSITIVE
                                )

                                .setTextColor(mauCam)

                        } else {

                            trangThai.text =
                                when (task.exception) {

                                    is FirebaseNetworkException ->
                                        "Không có kết nối mạng. Hãy kiểm tra Internet và thử lại."

                                    is FirebaseTooManyRequestsException ->
                                        "Bạn đã gửi quá nhiều yêu cầu. Vui lòng thử lại sau."

                                    else ->
                                        "Không gửi được yêu cầu. Vui lòng thử lại sau."
                                }

                            emailNhap.isEnabled = true

                            nutGui.isEnabled = true
                            nutGui.text = "Gửi liên kết"

                            nutHuy.isEnabled = true

                            hopThoai.setCancelable(true)

                            hopThoai.setCanceledOnTouchOutside(true)
                        }
                    }
            }
        }

        hopThoai.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )

        hopThoai.show()
    }

    // Chuyển màn hình
    private fun moTrang(
        trang: Class<out Activity>,
        role: String
    ) {

        tuyChon.edit()
            .putString("role", role)
            .apply()

        startActivity(

            Intent(this, trang).addFlags(

                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
            )
        )

        finish()
    }

    private fun dp(n: Int) =
        (n * resources.displayMetrics.density + 0.5f).toInt()
}
