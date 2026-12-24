package com.example.cookbookai

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Trang đánh giá xuất hiện sau khi hoàn thành nấu.
 * Đồng bộ đánh giá lên Cloud Firestore để mọi người cùng xem được.
 */
class DanhGiaActivity : CookBookActivity() {

    private lateinit var mon: MonAn
    private lateinit var sao: List<TextView>
    private lateinit var nhanXet: EditText
    private lateinit var nhanSao: TextView
    private lateinit var nutLuu: TextView
    private lateinit var khungDaLuu: LinearLayout
    private val luuTru by lazy { DuLieuCaNhan.prefs(this, "cookbook_danh_gia_mon") }
    private var diemDaChon = 0
    private var dangGui = false

    private fun danhGiaCuaToi() = FirebaseFirestore.getInstance()
        .collection("danh_gia_cong_thuc")
        .document(mon.ma)
        .collection("nguoi_dung")
        .document(FirebaseAuth.getInstance().currentUser!!.uid)

    private fun yeuCauDangNhap() {
        AlertDialog.Builder(this)
            .setTitle("Cần đăng nhập để gửi đánh giá")
            .setMessage("Bạn vẫn xem được nhận xét cộng đồng khi chưa đăng nhập. Để gửi đánh giá công khai, hãy đăng nhập tài khoản CookBook AI.")
            .setNegativeButton("Để sau", null)
            .setPositiveButton("Đăng nhập") { _, _ ->
                startActivity(Intent(this, TaiKhoanActivity::class.java))
            }
            .show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val maMon = intent.getStringExtra("ma_mon")
        val monTimDuoc = KhoMonAn.danhSach.firstOrNull { it.ma == maMon }
        if (monTimDuoc == null) {
            Toast.makeText(this, "Không tìm thấy món cần đánh giá", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        mon = monTimDuoc
        setContentView(R.layout.activity_danh_gia)



        findViewById<View>(R.id.btnTroLaiDanhGia).setOnClickListener { finish() }
        findViewById<TextView>(R.id.txtTenMonDanhGia).text = mon.ten
        findViewById<TextView>(R.id.txtLoaiMonDanhGia).text = mon.loai.uppercase(Locale("vi", "VN"))
        findViewById<ImageView>(R.id.imgMonDanhGia).apply {
            AnhMonOnline.hienThi(this, mon)
            clipToOutline = true
        }

        nhanSao = findViewById(R.id.txtNhanSao)
        nhanXet = findViewById(R.id.edtNhanXetDanhGia)
        nutLuu = findViewById(R.id.btnGuiDanhGia)
        khungDaLuu = findViewById(R.id.cardDanhGiaDaLuu)

        sao = listOf(
            R.id.saoDanhGia1, R.id.saoDanhGia2, R.id.saoDanhGia3,
            R.id.saoDanhGia4, R.id.saoDanhGia5
        ).map { findViewById<TextView>(it) }
        sao.forEachIndexed { index, textView ->
            textView.contentDescription = "Chọn ${index + 1} sao"
            textView.setOnClickListener { daChonSao = true; chonSao(index + 1) }
        }

        nutLuu.setOnClickListener { luuDanhGia() }
        findViewById<View>(R.id.btnKhamPhaThemMon).setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            })
            finish()
        }
        findViewById<View>(R.id.btnXoaDanhGia).setOnClickListener { xacNhanXoa() }

        val diemTruoc = luuTru.getInt("sao_${mon.ma}", 0)
        val noiDungTruoc = luuTru.getString("nhanxet_${mon.ma}", "").orEmpty()
        chonSao(savedInstanceState?.getInt("diem", diemTruoc) ?: diemTruoc)
        nhanXet.setText(savedInstanceState?.getString("nhanxet") ?: noiDungTruoc)
        hienThiDanhGiaDaLuu()
        taiDanhGiaTrenFirebase()
    }

    private var daChonSao = false

    private fun taiDanhGiaTrenFirebase() {
        if (FirebaseAuth.getInstance().currentUser == null) return
        danhGiaCuaToi().get().addOnSuccessListener { taiLieu ->
            if (!taiLieu.exists()) return@addOnSuccessListener
            val diem = taiLieu.getLong("diem")?.toInt() ?: return@addOnSuccessListener
            if (diem !in 1..5) return@addOnSuccessListener
            val noiDung = taiLieu.getString("nhanXet").orEmpty()
            // Không ghi đè nếu người dùng đang gõ.
            if (!daChonSao && !nhanXet.hasFocus() && !dangGui) {
                chonSao(diem)
                nhanXet.setText(noiDung)
            }
            luuTru.edit().putInt("sao_${mon.ma}", diem)
                .putString("nhanxet_${mon.ma}", noiDung)
                .putLong("ngay_${mon.ma}",
                    taiLieu.getTimestamp("updatedAt")?.toDate()?.time ?: System.currentTimeMillis())
                .apply()
            hienThiDanhGiaDaLuu()
        }.addOnFailureListener {
            Toast.makeText(this, "Chưa tải được đánh giá của bạn. Kiểm tra Firestore.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun chonSao(diem: Int) {
        diemDaChon = diem.coerceIn(0, 5)
        sao.forEachIndexed { index, textView ->
            textView.setTextColor(
                Color.parseColor(if (index < diemDaChon) "#F0A523" else "#D8D0CA")
            )
            textView.alpha = if (index < diemDaChon) 1f else 0.72f
        }
        nhanSao.text = when (diemDaChon) {
            1 -> "1/5 · Cần cải thiện"
            2 -> "2/5 · Chưa hài lòng lắm"
            3 -> "3/5 · Khá ổn"
            4 -> "4/5 · Ngon và dễ làm"
            5 -> "5/5 · Tuyệt vời!"
            else -> "Chạm vào các ngôi sao để đánh giá"
        }
    }

    private fun luuDanhGia() {
        if (dangGui) return
        if (diemDaChon == 0) {
            Toast.makeText(this, "Hãy chọn từ 1 đến 5 sao nhé", Toast.LENGTH_SHORT).show()
            return
        }
        val taiKhoan = FirebaseAuth.getInstance().currentUser
        if (taiKhoan == null) {
            yeuCauDangNhap()
            return
        }
        val noiDung = nhanXet.text.toString().trim()
        if (noiDung.length > 400) {
            nhanXet.error = "Nhận xét tối đa 400 ký tự"
            return
        }
        val ten = taiKhoan.displayName?.trim()?.take(50)?.takeIf { it.isNotBlank() }
            ?: "Người dùng CookBook"
        val duLieu = hashMapOf<String, Any>(
            "uid" to taiKhoan.uid,
            "tenHienThi" to ten,
            "diem" to diemDaChon,
            "nhanXet" to noiDung,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        dangGui = true
        nutLuu.isEnabled = false
        nutLuu.text = "Đang gửi đánh giá..."
        danhGiaCuaToi().set(duLieu)
            .addOnSuccessListener {
                luuTru.edit()
                    .putInt("sao_${mon.ma}", diemDaChon)
                    .putString("nhanxet_${mon.ma}", noiDung)
                    .putLong("ngay_${mon.ma}", System.currentTimeMillis())
                    .apply()
                (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)
                    ?.hideSoftInputFromWindow(nhanXet.windowToken, 0)
                nhanXet.clearFocus()
                hienThiDanhGiaDaLuu()
                Toast.makeText(this, "Đã đăng đánh giá công khai cho món ${mon.ten}", Toast.LENGTH_LONG).show()
            }
            .addOnFailureListener { loi ->
                Toast.makeText(this, "Gửi thất bại: ${loi.localizedMessage}", Toast.LENGTH_LONG).show()
            }
            .addOnCompleteListener {
                dangGui = false
                nutLuu.isEnabled = true
                nutLuu.text = "Gửi / Cập nhật đánh giá"
            }
    }

    private fun hienThiDanhGiaDaLuu() {
        val diem = luuTru.getInt("sao_${mon.ma}", 0)
        if (diem == 0) {
            khungDaLuu.visibility = View.GONE
            nutLuu.text = "Gửi đánh giá"
            return
        }

        khungDaLuu.visibility = View.VISIBLE
        nutLuu.text = "Cập nhật đánh giá"
        val tg = luuTru.getLong("ngay_${mon.ma}", 0L)
        val ngay = if (tg > 0L) SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale("vi", "VN"))
            .format(Date(tg)) else ""
        val noiDung = luuTru.getString("nhanxet_${mon.ma}", "").orEmpty()

        findViewById<TextView>(R.id.txtSaoDaLuu).text = "★".repeat(diem) + "☆".repeat(5 - diem)
        findViewById<TextView>(R.id.txtNgayDanhGia).text = ngay
        findViewById<TextView>(R.id.txtNoiDungDaLuu).text = if (noiDung.isBlank()) {
            "Bạn đã chấm $diem sao cho món này (chưa viết nhận xét)."
        } else noiDung
    }

    private fun xacNhanXoa() {
        if (FirebaseAuth.getInstance().currentUser == null) {
            yeuCauDangNhap()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Xóa đánh giá công khai?")
            .setMessage("Nhận xét của bạn sẽ không còn xuất hiện ở trang Chi tiết món ăn.")
            .setNegativeButton("Hủy", null)
            .setPositiveButton("Xóa") { _, _ ->
                danhGiaCuaToi().delete()
                    .addOnSuccessListener {
                        luuTru.edit().remove("sao_${mon.ma}")
                            .remove("nhanxet_${mon.ma}")
                            .remove("ngay_${mon.ma}").apply()
                        nhanXet.setText("")
                        chonSao(0)
                        hienThiDanhGiaDaLuu()
                        Toast.makeText(this, "Đã xóa đánh giá", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { loi ->
                        Toast.makeText(this, "Không xóa được: ${loi.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
            }.show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt("diem", diemDaChon)
        if (::nhanXet.isInitialized) outState.putString("nhanxet", nhanXet.text.toString())
        super.onSaveInstanceState(outState)
    }
}
